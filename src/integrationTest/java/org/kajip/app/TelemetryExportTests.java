package org.kajip.app;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.kajip.testing.IntegrationTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

// Export stays off unless a deployment turns it on, so nothing tries to reach a collector that is
// not there.
@SpringBootTest
@IntegrationTest
class TelemetryExportTests {

  @Autowired private Environment environment;

  @Test
  void tracesAreNotExportedByDefault() {
    assertThat(environment.getProperty("management.tracing.export.otlp.enabled"))
        .isEqualTo("false");
  }

  @Test
  void metricsAreNotExportedByDefault() {
    assertThat(environment.getProperty("management.otlp.metrics.export.enabled"))
        .isEqualTo("false");
  }
}
