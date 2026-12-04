package org.kajip.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.kajip.testing.ClassificationRules.testClassesAreAnnotatedWithAnyOf;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.EvaluationResult;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.platform.commons.annotation.Testable;
import org.kajip.testing.UnitTest;

@UnitTest
class ClassificationRulesTests {

  // Marks sample methods as tests for the rule without letting any test engine run them.
  @Testable
  @Retention(RetentionPolicy.RUNTIME)
  @Target(ElementType.METHOD)
  @interface SampleTest {}

  // Stands in for a category. UnitTest cannot: this enclosing class carries it, and ArchUnit
  // resolves enclosing classes from the classpath, so every sample would inherit it.
  @Retention(RetentionPolicy.RUNTIME)
  @Target(ElementType.TYPE)
  @interface SampleCategory {}

  static class Unannotated {
    class Nested {
      @SampleTest
      void sample() {
        // Only its annotation matters.
      }
    }
  }

  @SampleCategory
  static class Annotated {
    class Nested {
      @SampleTest
      void sample() {
        // Only its annotation matters.
      }
    }
  }

  private static EvaluationResult evaluate(Class<?>... classes) {
    return testClassesAreAnnotatedWithAnyOf(List.of(SampleCategory.class))
        .evaluate(new ClassFileImporter().importClasses(classes));
  }

  @Test
  void nestedTestsOfAnUnannotatedClassAreViolations() {
    assertThat(evaluate(Unannotated.class, Unannotated.Nested.class).hasViolation()).isTrue();
  }

  @Test
  void nestedTestsOfAnAnnotatedClassPass() {
    assertThat(evaluate(Annotated.class, Annotated.Nested.class).hasViolation()).isFalse();
  }
}
