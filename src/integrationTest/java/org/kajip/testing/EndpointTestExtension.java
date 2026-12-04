package org.kajip.testing;

import java.net.http.HttpClient;
import java.time.Duration;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.kajip.app.SpringBootTemplateApplication;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Resolves a {@link RestTestClient} for the app under test: the deployment named by the {@value
 * #BASE_URL} system property, or else the app started once in this JVM so that its coverage is
 * still recorded.
 */
public final class EndpointTestExtension implements ParameterResolver {

  static final String BASE_URL = "endpoint-test.base-url";
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
  // Long enough for the address lookup, which waits up to 5 s for zipcloud.
  private static final Duration READ_TIMEOUT = Duration.ofSeconds(30);

  @Override
  public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
    return parameter.getParameter().getType() == RestTestClient.class;
  }

  @Override
  public RestTestClient resolveParameter(ParameterContext parameter, ExtensionContext context) {
    return clientFor(baseUrl(context), READ_TIMEOUT);
  }

  // With no timeout, a deployment that accepts connections but never answers would hang the run.
  static RestTestClient clientFor(String baseUrl, Duration readTimeout) {
    JdkClientHttpRequestFactory requestFactory =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
    requestFactory.setReadTimeout(readTimeout);
    return RestTestClient.bindToServer(requestFactory).baseUrl(baseUrl).build();
  }

  // The app is handed to JUnit's store, which closes it after all tests; PMD cannot see that.
  @SuppressWarnings("PMD.CloseResource")
  private static String baseUrl(ExtensionContext context) {
    String configured = System.getProperty(BASE_URL, "");
    if (!configured.isBlank()) {
      return configured;
    }
    // Stored in the root store so every test class shares one app, closed after all tests.
    LocalApp app =
        context
            .getRoot()
            .getStore(ExtensionContext.Namespace.create(EndpointTestExtension.class))
            .computeIfAbsent(LocalApp.class, key -> LocalApp.start(), LocalApp.class);
    return app.baseUrl();
  }

  private record LocalApp(ConfigurableApplicationContext context) implements AutoCloseable {

    static LocalApp start() {
      return new LocalApp(
          SpringApplication.run(SpringBootTemplateApplication.class, "--server.port=0"));
    }

    String baseUrl() {
      return "http://localhost:" + context.getEnvironment().getProperty("local.server.port");
    }

    @Override
    public void close() {
      context.close();
    }
  }
}
