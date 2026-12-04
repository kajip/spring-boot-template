package org.kajip.testing;

import static com.tngtech.archunit.lang.conditions.ArchConditions.be;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.lang.annotation.Annotation;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/** Checks that every test class in a source set carries the annotation of its category. */
public final class ClassificationRules {

  // JUnit and ArchUnit mark their test annotations (@Test, @ParameterizedTest, @ArchTest) with it.
  private static final String TESTABLE = "org.junit.platform.commons.annotation.Testable";

  private ClassificationRules() {}

  /** Imports the compiled classes of a Gradle source set, relative to the project directory. */
  // ArchRule.check takes the concrete JavaClasses type, so there is no interface to return.
  @SuppressWarnings("PMD.LooseCoupling")
  public static JavaClasses classesIn(String sourceSet) {
    return new ClassFileImporter().importPath(Path.of("build/classes/java", sourceSet));
  }

  public static ArchRule testClassesAreAnnotatedWithAnyOf(
      List<Class<? extends Annotation>> annotations) {
    return classes()
        .that(declareTests())
        .and()
        .areTopLevelClasses()
        .should(be(annotatedWithAnyOf(annotations)));
  }

  private static DescribedPredicate<JavaClass> annotatedWithAnyOf(
      List<Class<? extends Annotation>> annotations) {
    return DescribedPredicate.describe(
        "annotated with any of "
            + annotations.stream().map(Class::getSimpleName).collect(Collectors.joining(", ")),
        javaClass -> annotations.stream().anyMatch(javaClass::isAnnotatedWith));
  }

  private static DescribedPredicate<JavaClass> declareTests() {
    return DescribedPredicate.describe(
        "declare tests",
        javaClass ->
            javaClass.getMembers().stream()
                .anyMatch(member -> member.isMetaAnnotatedWith(TESTABLE)));
  }
}
