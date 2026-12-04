package org.kajip.app;

import static org.kajip.testing.ClassificationRules.classesIn;
import static org.kajip.testing.ClassificationRules.testClassesAreAnnotatedWithAnyOf;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.kajip.testing.IntegrationTest;

@IntegrationTest
class IntegrationTestClassificationTests {

  @Test
  void integrationTestsAreClassified() {
    testClassesAreAnnotatedWithAnyOf(List.of(IntegrationTest.class))
        .check(classesIn("integrationTest"));
  }
}
