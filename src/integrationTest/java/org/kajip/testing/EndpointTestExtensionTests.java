package org.kajip.testing;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@IntegrationTest
class EndpointTestExtensionTests {

  // A deployment that accepts the connection but never answers must fail the test, not hang it.
  @Test
  @Timeout(value = 10, unit = TimeUnit.SECONDS)
  void clientGivesUpOnAServerThatNeverAnswers() throws IOException {
    try (ServerSocket silent = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
      String baseUrl = "http://127.0.0.1:" + silent.getLocalPort();

      assertThatThrownBy(() ->
              EndpointTestExtension.clientFor(baseUrl, Duration.ofMillis(200))
                  .get()
                  .uri("/actuator/health")
                  .exchange())
          .hasRootCauseInstanceOf(HttpTimeoutException.class);
    }
  }
}
