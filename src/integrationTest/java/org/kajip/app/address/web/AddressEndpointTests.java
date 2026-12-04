package org.kajip.app.address.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.kajip.testing.EndpointTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Calls the real zipcloud, so a failure here may be zipcloud's rather than ours: rerun before
 * investigating. Keep the calls to these two; zipcloud may limit how often it is called.
 */
@EndpointTest
class AddressEndpointTests {

  private final RestTestClient client;

  AddressEndpointTests(RestTestClient client) {
    this.client = client;
  }

  // Contains rather than equals: zipcloud's data is updated monthly and may add entries.
  @Test
  void addressesAreLookedUpFromZipcloud() {
    client
        .get()
        .uri("/addresses/1000001")
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$[*].prefecture")
        .<List<String>>value(values -> assertThat(values).contains("東京都"))
        .jsonPath("$[*].city")
        .<List<String>>value(values -> assertThat(values).contains("千代田区"))
        .jsonPath("$[*].town")
        .<List<String>>value(values -> assertThat(values).contains("千代田"));
  }

  @Test
  void unknownZipcodeIsNotFound() {
    client
        .get()
        .uri("/addresses/0000000")
        .exchange()
        .expectStatus()
        .isNotFound()
        .expectHeader()
        .contentType(MediaType.APPLICATION_PROBLEM_JSON);
  }
}
