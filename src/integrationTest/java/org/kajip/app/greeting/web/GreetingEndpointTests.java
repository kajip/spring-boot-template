package org.kajip.app.greeting.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.kajip.testing.EndpointTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

@EndpointTest
class GreetingEndpointTests {

  private final RestTestClient client;

  GreetingEndpointTests(RestTestClient client) {
    this.client = client;
  }

  private static String body(String message) {
    return "{\"message\":\"" + message + "\"}";
  }

  @Test
  void greetingsAreReadFromDatabase() {
    client
        .get()
        .uri("/greetings")
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$[*].message")
        .<List<String>>value(values -> assertThat(values).contains("Hello, World!"));
  }

  @Test
  void greetingCanBeCreatedReadUpdatedAndDeleted() {
    URI location =
        client
            .post()
            .uri("/greetings")
            .contentType(MediaType.APPLICATION_JSON)
            .body(body("endpoint-test: created"))
            .exchange()
            .expectStatus()
            .isCreated()
            .returnResult()
            .getResponseHeaders()
            .getLocation();
    // Only the path: behind a proxy the scheme and host may differ from the URL the tests use.
    String path = Objects.requireNonNull(location).getPath();
    boolean deleted = false;
    try {
      expectMessage(path, "endpoint-test: created");

      client
          .put()
          .uri(path)
          .contentType(MediaType.APPLICATION_JSON)
          .body(body("endpoint-test: updated"))
          .exchange()
          .expectStatus()
          .isOk();
      expectMessage(path, "endpoint-test: updated");

      client.delete().uri(path).exchange().expectStatus().isNoContent();
      deleted = true;

      client
          .get()
          .uri(path)
          .exchange()
          .expectStatus()
          .isNotFound()
          .expectBody()
          .jsonPath("$.status")
          .isEqualTo(404);
    } finally {
      // The tests commit, so a failure part-way must still remove what it created.
      if (!deleted) {
        client.delete().uri(path).exchange();
      }
    }
  }

  private void expectMessage(String path, String message) {
    client
        .get()
        .uri(path)
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.message")
        .isEqualTo(message);
  }

  @Test
  void updatingAMissingGreetingIsNotFound() {
    client
        .put()
        .uri("/greetings/{id}", Long.MAX_VALUE)
        .contentType(MediaType.APPLICATION_JSON)
        .body(body("endpoint-test: missing"))
        .exchange()
        .expectStatus()
        .isNotFound()
        .expectHeader()
        .contentType(MediaType.APPLICATION_PROBLEM_JSON);
  }
}
