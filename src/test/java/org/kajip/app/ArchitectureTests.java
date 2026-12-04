package org.kajip.app;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTag;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.GeneralCodingRules;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RestController;

// ArchUnit runs the @ArchTest fields as tests, which PMD does not recognize.
@SuppressWarnings("PMD.TestClassWithoutTestCases")
@AnalyzeClasses(packages = "org.kajip.app", importOptions = ImportOption.DoNotIncludeTests.class)
@ArchTag("architecture")
class ArchitectureTests {

  // Anchored to this project: "..web.." alone would also match org.springframework.web.
  private static final String WEB = "org.kajip.app..web..";
  private static final String SERVICE = "org.kajip.app..service..";
  private static final String DOMAIN = "org.kajip.app..domain..";
  private static final String PERSISTENCE = "org.kajip.app..persistence..";
  private static final String CLIENT = "org.kajip.app..client..";

  private static final String WEB_LAYER = "Web";
  private static final String SERVICE_LAYER = "Service";
  private static final String PERSISTENCE_LAYER = "Persistence";
  private static final String CLIENT_LAYER = "Client";
  private static final String DOMAIN_LAYER = "Domain";

  @ArchTest
  static final ArchRule FEATURE_CLASSES_BELONG_TO_A_LAYER =
      classes()
          .that()
          .resideOutsideOfPackage("org.kajip.app")
          .should()
          .resideInAnyPackage(WEB, SERVICE, DOMAIN, PERSISTENCE, CLIENT);

  @ArchTest
  static final ArchRule ONLY_THE_ENTRY_POINT_IS_IN_THE_ROOT_PACKAGE =
      classes()
          .that()
          .resideInAPackage("org.kajip.app")
          .should()
          .haveSimpleNameEndingWith("Application");

  @ArchTest
  static final ArchRule LAYERS_DEPEND_ONLY_DOWNWARD =
      layeredArchitecture()
          .consideringOnlyDependenciesInLayers()
          .layer(WEB_LAYER)
          .definedBy(WEB)
          .layer(SERVICE_LAYER)
          .definedBy(SERVICE)
          .layer(PERSISTENCE_LAYER)
          .definedBy(PERSISTENCE)
          .layer(CLIENT_LAYER)
          .definedBy(CLIENT)
          .layer(DOMAIN_LAYER)
          .definedBy(DOMAIN)
          .whereLayer(WEB_LAYER)
          .mayNotBeAccessedByAnyLayer()
          .whereLayer(SERVICE_LAYER)
          .mayOnlyBeAccessedByLayers(WEB_LAYER)
          .whereLayer(PERSISTENCE_LAYER)
          .mayOnlyBeAccessedByLayers(SERVICE_LAYER)
          .whereLayer(CLIENT_LAYER)
          .mayOnlyBeAccessedByLayers(SERVICE_LAYER)
          .whereLayer(DOMAIN_LAYER)
          .mayOnlyBeAccessedByLayers(WEB_LAYER, SERVICE_LAYER, PERSISTENCE_LAYER, CLIENT_LAYER);

  @ArchTest
  static final ArchRule CONTROLLERS_RESIDE_IN_WEB =
      classes().that().areAnnotatedWith(RestController.class).should().resideInAPackage(WEB);

  @ArchTest
  static final ArchRule SERVICES_RESIDE_IN_SERVICE =
      classes().that().areAnnotatedWith(Service.class).should().resideInAPackage(SERVICE);

  // The service layer owns transaction boundaries, so code copied from it keeps them. A service
  // that never touches the database has no transaction to bound.
  @ArchTest
  static final ArchRule SERVICES_USING_PERSISTENCE_ARE_TRANSACTIONAL =
      classes()
          .that()
          .areAnnotatedWith(Service.class)
          .and(dependOnClassesIn(PERSISTENCE))
          .should()
          .beAnnotatedWith(Transactional.class);

  @ArchTest
  static final ArchRule REPOSITORIES_RESIDE_IN_PERSISTENCE =
      classes().that().areAssignableTo(Repository.class).should().resideInAPackage(PERSISTENCE);

  @ArchTest
  static final ArchRule FEATURES_ARE_FREE_OF_CYCLES =
      slices().matching("org.kajip.app.(*)..").should().beFreeOfCycles();

  @ArchTest
  static final ArchRule NO_FIELD_INJECTION =
      GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

  @ArchTest
  static final ArchRule NO_STANDARD_STREAMS =
      GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

  private static DescribedPredicate<JavaClass> dependOnClassesIn(String packageIdentifier) {
    DescribedPredicate<JavaClass> inPackage =
        JavaClass.Predicates.resideInAPackage(packageIdentifier);
    return DescribedPredicate.describe(
        "depend on classes in " + packageIdentifier,
        javaClass ->
            javaClass.getDirectDependenciesFromSelf().stream()
                .anyMatch(dependency -> inPackage.test(dependency.getTargetClass())));
  }
}
