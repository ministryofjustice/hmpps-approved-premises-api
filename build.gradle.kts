import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

// Patch the separate Gradle plugin classpath (including OWASP Dependency Check)
// until the HMPPS Gradle plugin brings in the fix for CVE-2026-135460.
buildscript {
  configurations.named("classpath") {
    resolutionStrategy.force(
      "org.apache.httpcomponents.client5:httpclient5:5.6.6",
      "org.apache.httpcomponents.client5:httpclient5-cache:5.6.6",
      "org.apache.httpcomponents.client5:httpclient5-fluent:5.6.6",
      "org.apache.httpcomponents.client5:httpclient5-observation:5.6.6",
    )
  }
}

plugins {
  id("uk.gov.justice.hmpps.gradle-spring-boot") version "11.2.0"
  kotlin("plugin.spring") version "2.5.0"
  kotlin("plugin.jpa") version "2.5.0"
  id("dev.detekt") version "2.0.0-alpha.8"
}

// Explicitly override the HMPPS Spring Boot BOM until it includes the fix for CVE-2026-135460.
dependencyManagement {
  dependencies {
    dependencySet("org.apache.httpcomponents.client5:5.6.6") {
      entry("httpclient5")
      entry("httpclient5-cache")
      entry("httpclient5-fluent")
      entry("httpclient5-observation")
    }
  }
}

kotlin {
  jvmToolchain(25)
}

// detekt must use a specific kotlin version when running, this block ensures it's using the correct version
// this is variation on https://detekt.dev/docs/gettingstarted/gradle/#gradle-runtime-dependencies
configurations.matching { it.name == "detekt" }.all {
  resolutionStrategy.eachDependency {
    if (requested.group == "org.jetbrains.kotlin") {
      useVersion(dev.detekt.gradle.plugin.getSupportedKotlinVersion())
    }
  }
}

dependencies {
  val hmppsSpringBootStarterVersion = "3.1.0"
  implementation("uk.gov.justice.service.hmpps:hmpps-kotlin-spring-boot-starter:$hmppsSpringBootStarterVersion")
  implementation("org.springframework.boot:spring-boot-starter-flyway")
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
  implementation("org.springframework.boot:spring-boot-starter-webclient")
  implementation("org.springframework.boot:spring-boot-starter-webflux")
  implementation("org.springframework.boot:spring-boot-starter-data-jpa")
  implementation("org.springframework.retry:spring-retry")
  implementation("io.hypersistence:hypersistence-utils-hibernate-71:3.16.0")
  implementation("org.hibernate.orm:hibernate-spatial")
  implementation("org.hibernate.orm:hibernate-jcache")
  implementation("org.springframework.boot:spring-boot-starter-data-redis")
  implementation("org.springframework.boot:spring-boot-starter-cache")
  implementation("com.github.ben-manes.caffeine:caffeine")
  implementation("com.google.guava:guava:33.7.2-jre")
  dependencies {
    implementation("org.javers:javers-core:7.13.2")
    runtimeOnly("io.github.classgraph:classgraph:4.8.201")
  }
  implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.1.1")
  constraints {
    implementation("org.webjars:swagger-ui:5.34.1") {
      because("swagger-ui 5.34.0 bundles DOMPurify 3.4.16 (CVE-2026-116802/3/4), fixed in 5.34.1")
    }
    implementation("org.json:json:20261213") {
      because("org.json versions before 20260719 are vulnerable to CVE-2026-59171")
    }
  }

  implementation("org.springframework.boot:spring-boot-starter-security")
  implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
  implementation("org.springframework.boot:spring-boot-starter-oauth2-client")
  implementation("io.sentry:sentry-spring-boot-4:8.67.0")

  runtimeOnly("org.postgresql:postgresql:42.7.15")
  runtimeOnly("org.ehcache:ehcache")
  runtimeOnly("org.flywaydb:flyway-database-postgresql")

  implementation(kotlin("reflect"))

  implementation("com.github.doyaaaaaken:kotlin-csv-jvm:1.10.0")

  implementation("org.jetbrains.kotlinx:dataframe:0.15.0") {
    exclude(group = "org.jetbrains.kotlinx", module = "dataframe-openapi")
    exclude(group = "org.jetbrains.kotlinx", module = "dataframe-arrow")
    exclude(group = "org.jetbrains.kotlinx", module = "dataframe-jdbc")
  }
  implementation("org.apache.poi:poi-ooxml:6.0.0")

  implementation("io.arrow-kt:arrow-core:2.3.0.1")

  implementation("com.opencsv:opencsv:5.12.0")
  implementation("software.amazon.awssdk:s3:2.60.2")

  val shedLockVersion = "7.12.0"
  implementation("net.javacrumbs.shedlock:shedlock-spring:$shedLockVersion")
  implementation("net.javacrumbs.shedlock:shedlock-provider-redis-spring:$shedLockVersion")

  implementation("org.jetbrains.kotlinx:dataframe-excel:0.15.0")

  implementation("uk.gov.justice.service.hmpps:hmpps-sqs-spring-boot-starter:7.6.0")
  implementation("uk.gov.service.notify:notifications-java-client:6.2.1-RELEASE")

  testImplementation("io.github.bluegroundltd:kfactory:1.0.0")
  testImplementation("io.mockk:mockk:1.14.12")
  testImplementation("org.wiremock.integrations:wiremock-spring-boot:4.4.3")

  testImplementation("uk.gov.justice.service.hmpps:hmpps-kotlin-spring-boot-starter-test:$hmppsSpringBootStarterVersion")
  testImplementation("uk.gov.justice.service.hmpps:hmpps-subject-access-request-test-support:2.12.0")
  // Used directly in our tests for JSON response assertions.
  // Also aligned with the approach used in the SAR team's tests.
  testImplementation("net.javacrumbs.json-unit:json-unit-assertj:6.4.1")

  testImplementation("com.ninja-squad:springmockk:5.0.1")
  testImplementation("org.springframework.boot:spring-boot-webtestclient")
  testImplementation("org.zalando:logbook-spring-boot-starter:4.2.0")

  testImplementation("io.swagger.parser.v3:swagger-parser:2.1.48") {
    exclude(group = "io.swagger.core.v3")
  }

  testImplementation("org.awaitility:awaitility:4.4.0")
}

springBoot {
  mainClass.set("uk.gov.justice.digital.hmpps.approvedpremisesapi.ApplicationKt")
}

kotlin.compilerOptions.freeCompilerArgs.add("-Xannotation-default-target=param-property")

// The `buildDir` built-in property has been deprecated in favour of `layout.buildDirectory`
// This is used in multiple places, so for convenience `buildDir` is redefined here.
val buildDir = layout.buildDirectory.asFile.get()

tasks {
  withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
    compilerOptions.jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_25
    finalizedBy("generateCas1Roles")
    getByName("check") {
      dependsOn(":ktlintCheck", "detekt")
    }
  }

  compileJava { enabled = false }
  compileTestJava { enabled = false }
}

// set the generated set globally
sourceSets {
  main {
    kotlin {
      srcDirs("src/main/kotlin", "$buildDir/generated/src/main/kotlin")
    }
  }
}

tasks.register("bootRunDebug") {
  group = "application"
  description = "Runs this project as a Spring Boot application with debug configuration"
  doFirst {
    tasks.bootRun.configure {
      jvmArgs("-Xmx512m", "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=32323")
    }
  }
  finalizedBy("bootRun")
}

tasks.bootRun {
  System.getenv()["BOOT_RUN_ENV_FILE"]?.let { envFilePath ->
    println("Reading env vars from file $envFilePath")
    file(envFilePath).readLines().forEach {
      if (it.isNotBlank() && !it.startsWith("#")) {
        val (key, value) = it.split("=", limit = 2)
        println("Setting env var $key")
        environment(key, value)
      }
    }
  }
}

tasks.withType<Test> {
  jvmArgs("--add-opens", "java.base/java.lang=ALL-UNNAMED", "--add-opens", "java.base/java.lang.reflect=ALL-UNNAMED", "--add-opens", "java.base/java.time=ALL-UNNAMED")

  afterEvaluate {
    if (environment["CI"] != null) {
      maxParallelForks = Runtime.getRuntime().availableProcessors()
      println("Running in CI - setting max test processes to number of processors: $maxParallelForks")
    } else {
      maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).takeIf { it > 0 } ?: 1
      println("Setting max test processes to recommended half of available: $maxParallelForks")
    }
  }
}

tasks.register<Test>("integrationTest") {
  group = "verification"

  testClassesDirs = sourceSets["test"].output.classesDirs
  classpath = sourceSets["test"].runtimeClasspath

  useJUnitPlatform {
    includeTags("integration")
  }

  reports {
    junitXml.outputLocation.set(file("$buildDir/test-results/integrationTest"))
  }
}

tasks.register<Exec>("ensureTestDatabase") {
  group = "sar"
  description = "Runs script/test_database if the integration test database is not already accepting connections"

  commandLine("script/test_database")
  onlyIf {
    val running = try {
      Socket().use { it.connect(InetSocketAddress("localhost", 5433), 1000) }
      true
    } catch (e: IOException) {
      false
    }
    !running
  }
}

tasks.register<Test>("generateSarPdfs") {
  dependsOn("ensureTestDatabase")
  group = "sar"
  description = "Runs the SAR compliance report tests for all CAS services and writes a PDF per service to build/test-generated"

  testClassesDirs = sourceSets["test"].output.classesDirs
  classpath = sourceSets["test"].runtimeClasspath

  useJUnitPlatform()
  filter {
    includeTestsMatching("*SarComplianceTest.*report should render as expected")
  }

  // Ensures PDFs are produced even when the HTML fixtures are out of date
  environment("SAR_GENERATE_ACTUAL", "true")
  outputs.upToDateWhen { false }

  reports {
    junitXml.outputLocation.set(file("$buildDir/test-results/generateSarPdfs"))
  }

  doLast {
    fileTree("$buildDir/test-generated") { include("*-sar-generated-report.pdf") }.forEach {
      println("Generated SAR PDF: ${it.relativeTo(projectDir)}")
    }
  }
}

tasks.register<Test>("updateSarSchemaTrackers") {
  group = "sar"
  description = "Updates expected-flyway-schema-version in application-test-sar.yml and regenerates sar/cas-entities-schema.json."

  testClassesDirs = sourceSets["test"].output.classesDirs
  classpath = sourceSets["test"].runtimeClasspath

  useJUnitPlatform()
  filter {
    includeTestsMatching("*SarIntegrationTest*JpaEntitiesTest*")
  }

  environment("SAR_GENERATE_ACTUAL", "true")
  outputs.upToDateWhen { false }
  // The generated schema is compared to the fixture before being written, so the task may report test failures
  ignoreFailures = true

  reports {
    junitXml.outputLocation.set(file("$buildDir/test-results/updateSarSchema"))
  }

  val migrationsDir = file("src/main/resources/db/migration/all")
  val sarConfig = file("src/test/resources/application-test-sar.yml")
  val generatedSchema = file("src/test/resources/entity-schema.json.log")
  val schemaFixture = file("src/test/resources/sar/cas-entities-schema.json")

  doFirst {
    val latestVersion = migrationsDir.listFiles { f -> f.name.matches(Regex("""\d+__.*\.sql""")) }!!
      .maxOf { it.name.substringBefore("__").toLong() }
    val updated = sarConfig.readText().replace(
      Regex("""(expected-flyway-schema-version:\s*)\d+"""),
      "$1$latestVersion",
    )
    sarConfig.writeText(updated)
    println("Set expected-flyway-schema-version to $latestVersion")
    // Avoid copying a stale file from a previous run if nothing is regenerated
    generatedSchema.delete()
  }

  doLast {
    if (generatedSchema.exists()) {
      generatedSchema.copyTo(schemaFixture, overwrite = true)
      generatedSchema.delete()
      println("Updated ${schemaFixture.relativeTo(projectDir)}")
    } else {
      println("No schema generated; ${schemaFixture.relativeTo(projectDir)} left unchanged")
    }
  }
}

tasks.register<Test>("updateSarFixtures") {
  dependsOn("ensureTestDatabase")
  group = "sar"
  description = "Regenerates the expected API response and HTML report fixtures for all CAS services in src/test/resources/sar."

  testClassesDirs = sourceSets["test"].output.classesDirs
  classpath = sourceSets["test"].runtimeClasspath

  useJUnitPlatform()
  filter {
    includeTestsMatching("*SarComplianceTest*")
  }

  environment("SAR_GENERATE_ACTUAL", "true")
  outputs.upToDateWhen { false }
  // Tests fail when the existing fixtures are out of date, which is the situation this task fixes
  ignoreFailures = true

  reports {
    junitXml.outputLocation.set(file("$buildDir/test-results/updateSarFixtures"))
  }

  val resourcesDir = file("src/test/resources")
  val fixturesDir = file("src/test/resources/sar")
  val generatedFixtures = { resourcesDir.listFiles { f -> f.name.matches(Regex("""cas.*-expected-(api-response\.json|report\.html)\.log""")) }!! }

  doFirst {
    // Avoid copying stale files from a previous run
    generatedFixtures().forEach { it.delete() }
  }

  doLast {
    generatedFixtures().forEach {
      val target = fixturesDir.resolve(it.name.removeSuffix(".log"))
      it.copyTo(target, overwrite = true)
      it.delete()
      println("Updated ${target.relativeTo(projectDir)}")
    }
  }
}

tasks.register<Test>("unitTest") {
  group = "verification"
  testClassesDirs = sourceSets["test"].output.classesDirs
  classpath = sourceSets["test"].runtimeClasspath

  useJUnitPlatform {
    excludeTags("integration")
  }

  reports {
    junitXml.outputLocation.set(file("$buildDir/test-results/unitTest"))
  }
}
tasks.register<JavaExec>("generateCas1Roles") {
  group = "build"
  description = "Generates the built-cas1-roles.json file using Cas1RolesFileGenerator."

  mainClass.set("uk.gov.justice.digital.hmpps.approvedpremisesapi.service.cas1.Cas1UserRoleJsonFileGenerator")

  classpath = sourceSets["main"].runtimeClasspath

  outputs.file(file("built-cas1-roles.json"))
}

allOpen {
  annotations("jakarta.persistence.Entity")
}

tasks {
  withType<JavaExec> {
    jvmArgs.plus("--add-opens")
    jvmArgs.plus("java.base/java.lang=ALL-UNNAMED")
  }
}

tasks.getByName("runKtlintCheckOverMainSourceSet").dependsOn("assemble")

detekt {
  config.setFrom("./detekt.yml")
  buildUponDefaultConfig = true
  ignoreFailures = false
  baseline = file("./detekt-baseline.xml")
}

dependencyCheck {
  suppressionFiles.add(".cas-api-dependency-check-ignore.xml")
}

tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
  source = source.asFileTree.matching {
    exclude("**/uk/gov/justice/digital/hmpps/approvedpremisesapi/api/**")
  }
}

tasks.withType<dev.detekt.gradle.DetektCreateBaselineTask>().configureEach {
  source = source.asFileTree.matching {
    exclude("**/uk/gov/justice/digital/hmpps/approvedpremisesapi/api/**")
  }
}

tasks.register("printRuntimeClasspath") {
  println(sourceSets.main.get().runtimeClasspath.asPath)
}
