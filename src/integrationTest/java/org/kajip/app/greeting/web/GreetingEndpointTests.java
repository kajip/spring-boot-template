package org.kajip.app.greeting.web;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.kajip.testing.IntegrationTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@IntegrationTest
class GreetingEndpointTests {

  @Autowired private MockMvc mockMvc;

  @Test
  void greetingsAreReadFromDatabase() throws Exception {
    mockMvc
        .perform(get("/greetings"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].message", hasItem("Hello, World!")));
  }
}
