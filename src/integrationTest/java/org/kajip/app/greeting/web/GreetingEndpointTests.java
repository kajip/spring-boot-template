package org.kajip.app.greeting.web;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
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

  @Test
  void greetingCanBeCreatedReadUpdatedAndDeleted() throws Exception {
    String location =
        mockMvc
            .perform(
                post("/greetings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"message\":\"Created\"}"))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getHeader("Location");

    mockMvc
        .perform(get(location))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.message").value("Created"));

    mockMvc
        .perform(
            put(location)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"Updated\"}"))
        .andExpect(status().isOk());

    mockMvc
        .perform(get(location))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.message").value("Updated"));

    mockMvc.perform(delete(location)).andExpect(status().isNoContent());

    mockMvc
        .perform(get(location))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404));
  }

  @Test
  void updatingAMissingGreetingIsNotFound() throws Exception {
    mockMvc
        .perform(
            put("/greetings/" + Long.MAX_VALUE)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"x\"}"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }
}
