package org.kajip.app.greeting.web;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.kajip.app.greeting.domain.Greeting;
import org.kajip.app.greeting.service.GreetingNotFoundException;
import org.kajip.app.greeting.service.GreetingService;
import org.kajip.testing.UnitTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(GreetingController.class)
@UnitTest
class GreetingControllerTests {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private GreetingService service;

  @Test
  void greetingsReturnsWhatTheServiceFinds() throws Exception {
    given(service.findAll()).willReturn(List.of(new Greeting(1L, "Hi")));

    mockMvc
        .perform(get("/greetings"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(1))
        .andExpect(jsonPath("$[0].message").value("Hi"));
  }

  @Test
  void greetingReturnsOne() throws Exception {
    given(service.findById(1L)).willReturn(new Greeting(1L, "Hi"));

    mockMvc
        .perform(get("/greetings/1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.message").value("Hi"));
  }

  @Test
  void greetingReturnsProblemWhenMissing() throws Exception {
    given(service.findById(9L)).willThrow(new GreetingNotFoundException(9L));

    mockMvc
        .perform(get("/greetings/9"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.title").value("Greeting not found"))
        .andExpect(jsonPath("$.detail").value("Greeting 9 not found"));
  }

  @Test
  void greetingRejectsNonNumericId() throws Exception {
    mockMvc
        .perform(get("/greetings/abc"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }
}
