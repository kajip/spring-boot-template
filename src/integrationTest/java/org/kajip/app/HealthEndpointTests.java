package org.kajip.app;

import org.junit.jupiter.api.Test;
import org.kajip.testing.EndpointTest;
import org.springframework.test.web.servlet.client.RestTestClient;

@EndpointTest
class HealthEndpointTests {

  private final RestTestClient client;

  HealthEndpointTests(RestTestClient client) {
    this.client = client;
  }

  @Test
  void healthIsUpWhenTheDatabaseIsReachable() {
    client
        .get()
        .uri("/actuator/health")
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.status")
        .isEqualTo("UP");
  }

  @Test
  void otherEndpointsAreNotExposed() {
    client.get().uri("/actuator/env").exchange().expectStatus().isNotFound();
  }
}
