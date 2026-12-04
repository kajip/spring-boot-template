package org.kajip.app;

import static org.kajip.testing.ClassificationRules.classesIn;
import static org.kajip.testing.ClassificationRules.testClassesAreAnnotatedWithAnyOf;

import com.tngtech.archunit.junit.ArchTag;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.kajip.testing.IntegrationTest;
import org.kajip.testing.UnitTest;

@UnitTest
class TestClassificationTests {

  @Test
  void unitTestsAreClassified() {
    // IntegrationTest is allowed only until the integration tests move to their own suite.
    testClassesAreAnnotatedWithAnyOf(List.of(UnitTest.class, ArchTag.class, IntegrationTest.class))
        .check(classesIn("test"));
  }
}
