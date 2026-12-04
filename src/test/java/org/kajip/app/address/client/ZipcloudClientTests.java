package org.kajip.app.address.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.kajip.app.address.domain.Address;
import org.kajip.testing.UnitTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

@UnitTest
class ZipcloudClientTests {

  private static final String BASE_URL = "https://zipcloud.example";
  private static final String ZIPCODE = "1000001";
  private static final String SEARCH = BASE_URL + "/api/search?zipcode=";

  private final MockRestServiceServer server;
  private final ZipcloudClient client;

  ZipcloudClientTests() {
    RestClient.Builder builder =
        ZipcloudClientConfiguration.configure(
            RestClient.builder(),
            new ZipcloudProperties(
                URI.create(BASE_URL), Duration.ofSeconds(2), Duration.ofSeconds(5)));
    // Bound after configure so the mock replaces the real request factory.
    server = MockRestServiceServer.bindTo(builder).build();
    client = new ZipcloudClient(builder.build(), JsonMapper.builder().build());
  }

  private void answer(String zipcode, String body) {
    server.expect(requestTo(SEARCH + zipcode)).andRespond(withSuccess(body, MediaType.TEXT_PLAIN));
  }

  private static String result(String town) {
    return """
    {"zipcode":"1000001","prefcode":"13","address1":"東京都","address2":"千代田区",\
    "address3":"%s","kana1":"ﾄｳｷｮｳﾄ","kana2":"ﾁﾖﾀﾞｸ","kana3":"ﾁﾖﾀﾞ"}\
    """
        .formatted(town);
  }

  @Test
  void searchReturnsAddresses() {
    answer(ZIPCODE, "{\"status\":200,\"message\":null,\"results\":[" + result("千代田") + "]}");

    assertThat(client.search(ZIPCODE)).containsExactly(new Address(ZIPCODE, "東京都", "千代田区", "千代田"));
  }

  @Test
  void searchReturnsEveryAddressOfAZipcode() {
    answer(
        ZIPCODE,
        "{\"status\":200,\"message\":null,\"results\":[" + result("一") + "," + result("二") + "]}");

    assertThat(client.search(ZIPCODE)).extracting(Address::town).containsExactly("一", "二");
  }

  @Test
  void searchReturnsEmptyWhenNothingMatches() {
    answer("0000000", "{\"status\":200,\"message\":null,\"results\":null}");

    assertThat(client.search("0000000")).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(ints = {400, 500})
  void searchThrowsWhenTheBodyReportsAFailure(int status) {
    answer(ZIPCODE, "{\"status\":" + status + ",\"message\":\"x\",\"results\":null}");

    assertThatThrownBy(() -> client.search(ZIPCODE)).isExactlyInstanceOf(ZipcloudException.class);
  }

  @Test
  void searchThrowsWhenTheServerFails() {
    server.expect(requestTo(SEARCH + ZIPCODE)).andRespond(withServerError());

    assertThatThrownBy(() -> client.search(ZIPCODE)).isExactlyInstanceOf(ZipcloudException.class);
  }

  @Test
  void searchThrowsWhenTheBodyIsUnreadable() {
    answer(ZIPCODE, "not json");

    assertThatThrownBy(() -> client.search(ZIPCODE)).isExactlyInstanceOf(ZipcloudException.class);
  }

  @Test
  void searchThrowsWhenTheBodyIsEmpty() {
    answer(ZIPCODE, "");

    assertThatThrownBy(() -> client.search(ZIPCODE)).isExactlyInstanceOf(ZipcloudException.class);
  }

  @Test
  void searchThrowsTimeoutWhenTheServerIsSlow() {
    server
        .expect(requestTo(SEARCH + ZIPCODE))
        .andRespond(withException(new SocketTimeoutException()));

    assertThatThrownBy(() -> client.search(ZIPCODE)).isInstanceOf(ZipcloudTimeoutException.class);
  }

  @Test
  void searchFailsWithoutTimeoutWhenTheServerRefusesTheConnection() throws IOException {
    int closedPort;
    try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
      closedPort = socket.getLocalPort();
    }

    assertThatThrownBy(() -> realClient(closedPort, Duration.ofMillis(200)).search(ZIPCODE))
        .isExactlyInstanceOf(ZipcloudException.class);
  }

  // Uses the real request factory against a local socket that never answers, to prove the read
  // timeout is applied and recognized; the mock server above replaces that factory.
  @Test
  void searchTimesOutAgainstAServerThatNeverAnswers() throws IOException {
    try (ServerSocket silent = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
      assertThatThrownBy(
              () -> realClient(silent.getLocalPort(), Duration.ofMillis(200)).search(ZIPCODE))
          .isInstanceOf(ZipcloudTimeoutException.class);
    }
  }

  private static ZipcloudClient realClient(int port, Duration readTimeout) {
    ZipcloudProperties properties =
        new ZipcloudProperties(
            URI.create("http://127.0.0.1:" + port), Duration.ofSeconds(1), readTimeout);
    return new ZipcloudClient(
        ZipcloudClientConfiguration.configure(RestClient.builder(), properties).build(),
        JsonMapper.builder().build());
  }
}
