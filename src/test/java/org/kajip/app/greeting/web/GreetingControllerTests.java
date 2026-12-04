package org.kajip.app.greeting.web;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.kajip.app.greeting.domain.Greeting;
import org.kajip.app.greeting.service.GreetingNotFoundException;
import org.kajip.app.greeting.service.GreetingService;
import org.kajip.testing.UnitTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(GreetingController.class)
@UnitTest
class GreetingControllerTests {

  private static final String UPDATED = "New";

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

  private ResultActions postGreeting(String body) throws Exception {
    return mockMvc.perform(
        post("/greetings").contentType(MediaType.APPLICATION_JSON).content(body));
  }

  private static String messageOfLength(int length) {
    return "{\"message\":\"" + "a".repeat(length) + "\"}";
  }

  @Test
  void createReturnsCreatedWithLocation() throws Exception {
    given(service.create("Hi")).willReturn(new Greeting(5L, "Hi"));

    postGreeting("{\"message\":\"Hi\"}")
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "http://localhost/greetings/5"))
        .andExpect(jsonPath("$.id").value(5))
        .andExpect(jsonPath("$.message").value("Hi"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"{\"message\":\"\"}", "{\"message\":\"   \"}", "{}", "not json"})
  void createRejectsInvalidInput(String body) throws Exception {
    postGreeting(body)
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    verifyNoInteractions(service);
  }

  @Test
  void createReportsWhichFieldIsInvalid() throws Exception {
    postGreeting("{\"message\":\"\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.message").isArray());
  }

  @Test
  void createRejectsMessagesLongerThan200Characters() throws Exception {
    postGreeting(messageOfLength(201))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    verifyNoInteractions(service);
  }

  @Test
  void createAcceptsAMessageOf200Characters() throws Exception {
    String message = "a".repeat(200);
    given(service.create(message)).willReturn(new Greeting(6L, message));

    postGreeting(messageOfLength(200)).andExpect(status().isCreated());
  }

  private ResultActions putGreeting(long id, String body) throws Exception {
    return mockMvc.perform(
        put("/greetings/" + id).contentType(MediaType.APPLICATION_JSON).content(body));
  }

  @Test
  void updateReturnsTheUpdatedGreeting() throws Exception {
    given(service.update(1L, UPDATED)).willReturn(new Greeting(1L, UPDATED));

    putGreeting(1L, "{\"message\":\"New\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.message").value(UPDATED));
  }

  @Test
  void updateReturnsProblemWhenMissing() throws Exception {
    given(service.update(9L, UPDATED)).willThrow(new GreetingNotFoundException(9L));

    putGreeting(9L, "{\"message\":\"New\"}")
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test
  void updateRejectsInvalidInput() throws Exception {
    putGreeting(1L, "{\"message\":\"\"}")
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    verifyNoInteractions(service);
  }

  @Test
  void deleteReturnsNoContent() throws Exception {
    mockMvc.perform(delete("/greetings/1")).andExpect(status().isNoContent());
    verify(service).delete(1L);
  }

  @Test
  void deleteReturnsProblemWhenMissing() throws Exception {
    willThrow(new GreetingNotFoundException(9L)).given(service).delete(9L);

    mockMvc
        .perform(delete("/greetings/9"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }
}
