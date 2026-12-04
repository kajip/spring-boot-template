package org.kajip.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.kajip.testing.IntegrationTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
    properties = {
      "springdoc.writer-with-default-pretty-printer=true",
      "springdoc.writer-with-order-by-keys=true"
    })
@AutoConfigureMockMvc
@IntegrationTest
class OpenApiDocumentTests {

  private static final String API_DOCS = "/v3/api-docs";
  private static final Path DOCUMENT = Path.of("doc/autogen/openapi.json");

  @Autowired private MockMvc mockMvc;

  private String currentDocument() throws Exception {
    return mockMvc
            .perform(get(API_DOCS))
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8)
        + "\n";
  }

  @Test
  void documentsTheEndpoints() throws Exception {
    assertThat(currentDocument()).contains("\"/greetings\"").contains("\"/\"");
  }

  @Test
  void documentsCreatedAsTheSuccessOfPost() throws Exception {
    mockMvc
        .perform(get(API_DOCS))
        .andExpect(jsonPath("$.paths['/greetings'].post.responses['201']").exists())
        .andExpect(jsonPath("$.paths['/greetings'].post.responses['200']").doesNotExist());
  }

  @Test
  void documentsTheMinimumLengthOfAGreetingMessage() throws Exception {
    mockMvc
        .perform(get(API_DOCS))
        .andExpect(
            jsonPath("$.components.schemas.GreetingRequest.properties.message.minLength").value(1));
  }

  @ParameterizedTest(name = "{1} {0} answers {2}")
  @CsvSource({
    "/greetings/{id}, get, 404",
    "/greetings/{id}, get, 400",
    "/greetings, post, 400",
    "/greetings/{id}, put, 400",
    "/greetings/{id}, put, 404",
    "/greetings/{id}, delete, 400",
    "/greetings/{id}, delete, 404",
    "/addresses/{zipcode}, get, 400",
    "/addresses/{zipcode}, get, 404",
    "/addresses/{zipcode}, get, 502",
    "/addresses/{zipcode}, get, 504"
  })
  void documentsErrorsAsProblemDetails(String path, String method, String status) throws Exception {
    mockMvc
        .perform(get(API_DOCS))
        .andExpect(
            jsonPath(
                    "$.paths['%s'].%s.responses['%s'].content['application/problem+json']"
                        .formatted(path, method, status))
                .exists());
  }

  // springdoc drops its default success response once an operation declares any response itself.
  @ParameterizedTest(name = "{1} {0} answers {2}")
  @CsvSource({
    "/greetings, get, 200",
    "/greetings/{id}, get, 200",
    "/greetings, post, 201",
    "/greetings/{id}, put, 200",
    "/greetings/{id}, delete, 204",
    "/addresses/{zipcode}, get, 200"
  })
  void keepsTheSuccessOfEveryOperation(String path, String method, String status) throws Exception {
    mockMvc
        .perform(get(API_DOCS))
        .andExpect(
            jsonPath("$.paths['%s'].%s.responses['%s']".formatted(path, method, status)).exists());
  }

  @Test
  void documentsOnlyTheErrorsAnOperationCanAnswer() throws Exception {
    mockMvc
        .perform(get(API_DOCS))
        .andExpect(jsonPath("$.paths['/greetings'].get.responses['404']").doesNotExist())
        .andExpect(jsonPath("$.paths['/greetings'].post.responses['404']").doesNotExist());
  }

  @Test
  void committedDocumentIsUpToDate() throws Exception {
    String current = currentDocument();
    if (Boolean.getBoolean("openapi.write")) {
      writeDocument(current);
    }
    assertThat(Files.readString(DOCUMENT))
        .as("doc/autogen/openapi.json is stale; run ./gradlew generateDocs")
        .isEqualTo(current);
  }

  private static void writeDocument(String document) throws IOException {
    Files.createDirectories(DOCUMENT.getParent());
    Files.writeString(DOCUMENT, document);
  }
}
