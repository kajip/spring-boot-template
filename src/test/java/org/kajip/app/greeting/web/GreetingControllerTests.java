package org.kajip.app.greeting.web;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.kajip.app.greeting.domain.Greeting;
import org.kajip.app.greeting.persistence.GreetingRepository;
import org.kajip.testing.UnitTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(GreetingController.class)
@UnitTest
class GreetingControllerTests {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private GreetingRepository repository;

  @Test
  void greetingsReturnsWhatTheRepositoryFinds() throws Exception {
    given(repository.findAll()).willReturn(List.of(new Greeting(1L, "Hi")));

    mockMvc
        .perform(get("/greetings"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(1))
        .andExpect(jsonPath("$[0].message").value("Hi"));
  }
}
