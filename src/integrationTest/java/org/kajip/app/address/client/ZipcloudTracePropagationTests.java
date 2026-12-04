package org.kajip.app.address.client;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.kajip.testing.IntegrationTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

// zipcloud calls must carry the caller's trace, so they show up as child spans of the request.
// Uses the application's own auto-configuration; slice tests configure a no-op tracer.
@SpringBootTest
@AutoConfigureTracing
@IntegrationTest
class ZipcloudTracePropagationTests {

  private static final String BASE_URL = "https://zipcloud.example";

  @Autowired private RestClient.Builder builder;
  @Autowired private ObservationRegistry observations;

  @Test
  void zipcloudCallsCarryTheTraceContext() {
    RestClient.Builder configured =
        ZipcloudClientConfiguration.configure(
            builder,
            new ZipcloudProperties(
                URI.create(BASE_URL), Duration.ofSeconds(2), Duration.ofSeconds(5)));
    MockRestServiceServer server = MockRestServiceServer.bindTo(configured).build();
    ZipcloudClient client = new ZipcloudClient(configured.build(), JsonMapper.builder().build());
    server
        .expect(requestTo(BASE_URL + "/api/search?zipcode=1000001"))
        .andExpect(
            header("traceparent", matchesPattern("00-[0-9a-f]{32}-[0-9a-f]{16}-[0-9a-f]{2}")))
        .andRespond(
            withSuccess(
                "{\"status\":200,\"message\":null,\"results\":null}", MediaType.TEXT_PLAIN));

    Observation.createNotStarted("lookup", observations).observe(() -> client.search("1000001"));

    server.verify();
  }
}
