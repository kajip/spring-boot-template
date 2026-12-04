package org.kajip.app.address.web;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.kajip.testing.IntegrationTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Calls the real zipcloud, so a failure here may be zipcloud's rather than ours: rerun before
 * investigating. Keep the calls to these two; zipcloud may limit how often it is called.
 */
@SpringBootTest
@AutoConfigureMockMvc
@IntegrationTest
class AddressEndpointTests {

  @Autowired private MockMvc mockMvc;

  // Contains rather than equals: zipcloud's data is updated monthly and may add entries.
  @Test
  void addressesAreLookedUpFromZipcloud() throws Exception {
    mockMvc
        .perform(get("/addresses/1000001"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].prefecture", hasItem("東京都")))
        .andExpect(jsonPath("$[*].city", hasItem("千代田区")))
        .andExpect(jsonPath("$[*].town", hasItem("千代田")));
  }

  @Test
  void unknownZipcodeIsNotFound() throws Exception {
    mockMvc
        .perform(get("/addresses/0000000"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }
}
