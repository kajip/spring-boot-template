plugins {
	java
	pmd
	jacoco
	`java-test-fixtures`
	id("org.springframework.boot") version "4.2.0"
	id("io.spring.dependency-management") version "1.1.7"
	id("com.diffplug.spotless") version "8.12.0"
	id("info.solidsoft.pitest") version "1.19.0"
}

group = "org.kajip"
version = "0.0.1-SNAPSHOT"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(25)
	}
}

repositories {
	mavenCentral()
}

dependencies {
	implementation("org.springframework.boot:spring-boot-starter-actuator")
	implementation("org.springframework.boot:spring-boot-starter-data-jdbc")
	implementation("org.springframework.boot:spring-boot-starter-flyway")
	implementation("org.springframework.boot:spring-boot-starter-restclient")
	implementation("org.springframework.boot:spring-boot-starter-opentelemetry")
	// Compile only: the annotations describe error responses for the OpenAPI document, which is
	// generated in tests; production neither serves the document nor needs these classes.
	// Keep in step with the version springdoc brings into the test classpath.
	compileOnly("io.swagger.core.v3:swagger-annotations:3.0.0")
	implementation("org.springframework.boot:spring-boot-starter-validation")
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.flywaydb:flyway-database-postgresql")
	runtimeOnly("org.postgresql:postgresql")
	testImplementation("com.tngtech.archunit:archunit-junit5:1.5.1") {
		// Its JUnit 1.x dependency otherwise pulls the launcher below the version Spring Boot uses.
		exclude(group = "org.junit.platform")
	}
	testImplementation("io.github.classgraph:classgraph:6.0.3")
	testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
	testImplementation("org.springframework.boot:spring-boot-starter-data-jdbc-test")
	testImplementation("org.springframework.boot:spring-boot-starter-flyway-test")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.springframework.boot:spring-boot-starter-opentelemetry-test")
	testImplementation("org.springframework.boot:spring-boot-starter-restclient-test")
	// Test scope only: the document is generated in tests and production does not serve it.
	testImplementation("org.springdoc:springdoc-openapi-starter-webmvc-api:3.2.1")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
	testFixturesApi("org.junit.jupiter:junit-jupiter-api")
	testFixturesApi("com.tngtech.archunit:archunit:1.5.1")
}

testing {
	suites {
		register<JvmTestSuite>("integrationTest") {
			dependencies {
				implementation(project())
				implementation(testFixtures(project()))
			}
			targets.all {
				testTask.configure { shouldRunAfter(tasks.test) }
			}
		}
	}
}

// Integration tests use the same libraries as unit tests; only database access tells them apart.
configurations["integrationTestImplementation"].extendsFrom(configurations.testImplementation.get())
configurations["integrationTestRuntimeOnly"].extendsFrom(configurations.testRuntimeOnly.get())

val integrationTest = tasks.named<Test>("integrationTest")

// Runs only the endpoint tests, against ENDPOINT_TEST_BASE_URL when it is set or else the app
// started in the test JVM. integrationTest never receives the URL, so check cannot reach a deployment.
val endpointTest = tasks.register<Test>("endpointTest") {
	group = "verification"
	description = "Runs the endpoint tests against ENDPOINT_TEST_BASE_URL or a locally started app."
	val integrationTestSourceSet = sourceSets["integrationTest"]
	testClassesDirs = integrationTestSourceSet.output.classesDirs
	classpath = integrationTestSourceSet.runtimeClasspath
	useJUnitPlatform { includeTags("endpoint") }
	val baseUrl = providers.environmentVariable("ENDPOINT_TEST_BASE_URL")
	inputs.property("baseUrl", baseUrl.orElse(""))
	doFirst { baseUrl.orNull?.let { systemProperty("endpoint-test.base-url", it) } }
	// The deployment's state is not an input Gradle can see, so a previous pass proves nothing.
	outputs.upToDateWhen { false }
	shouldRunAfter(integrationTest)
}

tasks.withType<JavaCompile>().configureEach {
	options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror"))
}

tasks.withType<Test>().configureEach {
	useJUnitPlatform()
	environment("SPRING_DATASOURCE_URL", "jdbc:postgresql://db:5432/app_test")
}

tasks.test {
	// Unit tests must not reach a database. Without this, one that tried would fall back to the
	// dev container's SPRING_DATASOURCE_URL and silently use the development database.
	environment("SPRING_DATASOURCE_URL", "jdbc:postgresql://unit-tests-use-no-database.invalid/none")
	// Likewise for zipcloud: a unit test that tried to call it would otherwise reach the real service.
	environment("ZIPCLOUD_BASE_URL", "https://unit-tests-use-no-network.invalid")
}

spotless {
	java {
		googleJavaFormat("2.0.0")
	}
}

pmd {
	toolVersion = "7.29.0"
	isConsoleOutput = true
	ruleSets = emptyList()
	ruleSetFiles = files("config/pmd/ruleset.xml")
}

jacoco {
	toolVersion = "0.8.16"
}

pitest {
	pitestVersion = "1.30.2"
	junit5PluginVersion = "1.2.3"
	targetClasses = setOf("org.kajip.app.*")
	excludedClasses = setOf("org.kajip.app.*Application")
	timestampedReports = false
	mutationThreshold = 80
	// Unit tests only: integration tests start Spring and PostgreSQL, which PIT would repeat for
	// every mutation.
	testSourceSets = setOf(sourceSets.test.get())
	// -Ppitest.full adds the integration tests for the weekly run (full-pitest.yml), too slow for
	// every pull request.
	if (providers.gradleProperty("pitest.full").isPresent) {
		testSourceSets = setOf(sourceSets.test.get(), sourceSets["integrationTest"])
		// It calls the real zipcloud: every mutation would call it again, and a zipcloud outage would
		// fail the test and count as a killed mutation, inflating the score.
		excludedTestClasses = setOf("org.kajip.app.address.web.AddressEndpointTests")
		jvmArgs = listOf(
			// PIT's child JVMs inherit the dev container's SPRING_DATASOURCE_URL, the development
			// database; a system property overrides it.
			"-Dspring.datasource.url=jdbc:postgresql://db:5432/app_test",
			// No test left in the run may reach zipcloud.
			"-Dzipcloud.base-url=https://pitest-uses-no-network.invalid",
		)
		reportDir = layout.buildDirectory.dir("reports/pitest-full")
	}
}

// The application entry point only delegates to Spring Boot, so it is not worth covering.
tasks.withType<JacocoReportBase>().configureEach {
	classDirectories.setFrom(
		sourceSets.main.get().output.asFileTree.matching { exclude("**/*Application.class") }
	)
}

tasks.withType<JacocoReport>().configureEach {
	reports.xml.required = true
	sourceDirectories.setFrom(sourceSets.main.get().allJava.srcDirs)
}

val jacocoIntegrationTestReport = tasks.register<JacocoReport>("jacocoIntegrationTestReport") {
	group = "verification"
	description = "Reports the coverage of the integration tests."
	executionData(integrationTest.get())
}

val jacocoMergedReport = tasks.register<JacocoReport>("jacocoMergedReport") {
	group = "verification"
	description = "Reports the coverage of the unit and integration tests together."
	dependsOn(tasks.test, integrationTest)
	executionData(tasks.test.get(), integrationTest.get())
}

tasks.jacocoTestCoverageVerification {
	// The threshold applies to both suites together, as it did before they were split.
	dependsOn(tasks.test, integrationTest)
	executionData(integrationTest.get())
	violationRules {
		rule {
			limit {
				counter = "LINE"
				minimum = "0.80".toBigDecimal()
			}
		}
	}
}

tasks.test {
	finalizedBy(tasks.jacocoTestReport)
}

integrationTest {
	finalizedBy(jacocoIntegrationTestReport)
}

val typos = tasks.register<Exec>("typos") {
	group = "verification"
	description = "Checks the project for typos. The typos binary is provided by the dev container."
	commandLine("typos")
}

val classDiagram = "doc/autogen/class-diagram.md"

val generateClassDiagram = tasks.register<JavaExec>("generateClassDiagram") {
	group = "documentation"
	description = "Generates the class diagram from the compiled main classes."
	classpath = sourceSets.test.get().runtimeClasspath
	mainClass = "org.kajip.app.ClassDiagramGenerator"
	args(sourceSets.main.get().java.classesDirectory.get().asFile.path, classDiagram)
}

val openApiDocument = "doc/autogen/openapi.json"

val generateOpenApi = tasks.register<Test>("generateOpenApi") {
	group = "documentation"
	description = "Generates the OpenAPI document from the running application context."
	testClassesDirs = sourceSets["integrationTest"].output.classesDirs
	classpath = sourceSets["integrationTest"].runtimeClasspath
	filter { includeTestsMatching("*OpenApiDocumentTests.committedDocumentIsUpToDate") }
	systemProperty("openapi.write", "true")
	outputs.upToDateWhen { false }
}

// Tests compare these files with the code, so editing one alone must rerun them.
tasks.test {
	mustRunAfter(generateClassDiagram)
	inputs.files(classDiagram)
}

integrationTest {
	mustRunAfter(generateOpenApi)
	inputs.files(openApiDocument)
}

// Integration tests apply the Flyway migrations to the database that tbls reads.
val generateSchemaDoc = tasks.register<Exec>("generateSchemaDoc") {
	group = "documentation"
	description = "Generates the ER diagram and table definitions with tbls."
	dependsOn(integrationTest)
	commandLine("tbls", "doc", "--rm-dist")
}

val verifySchemaDoc = tasks.register<Exec>("verifySchemaDoc") {
	group = "verification"
	description = "Fails when the generated schema documents differ from the database."
	dependsOn(integrationTest)
	mustRunAfter(generateSchemaDoc)
	// tbls diff only compares the Markdown documents, so check schema.json separately.
	commandLine(
		"sh", "-c",
		"tbls diff && tbls out -t json -o build/tmp/schema.json " +
			"&& cmp build/tmp/schema.json doc/autogen/schema/schema.json"
	)
}

tasks.register("generateDocs") {
	group = "documentation"
	description = "Regenerates the diagrams, schema documents and OpenAPI document under doc/autogen/."
	dependsOn(generateClassDiagram, generateOpenApi, generateSchemaDoc)
}

val testClaudeHooks = tasks.register<Exec>("testClaudeHooks") {
	group = "verification"
	description = "Tests the Claude Code Stop hook with a stubbed Dev Container CLI."
	commandLine(".claude/hooks/run-check.test.sh")
}

tasks.check {
	dependsOn(integrationTest, jacocoMergedReport, tasks.jacocoTestCoverageVerification, tasks.pitest, typos, verifySchemaDoc, testClaudeHooks)
}
