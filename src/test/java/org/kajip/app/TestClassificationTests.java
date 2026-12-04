package org.kajip.app;

import static org.kajip.testing.ClassificationRules.classesIn;
import static org.kajip.testing.ClassificationRules.testClassesAreAnnotatedWithAnyOf;

import com.tngtech.archunit.junit.ArchTag;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.kajip.testing.UnitTest;

@UnitTest
class TestClassificationTests {

  @Test
  void unitTestsAreClassified() {
    testClassesAreAnnotatedWithAnyOf(List.of(UnitTest.class, ArchTag.class))
        .check(classesIn("test"));
  }
}
