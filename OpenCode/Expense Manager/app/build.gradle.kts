// Top-level build file. Module configuration lives in app/build.gradle.kts.
//
// AGP 9 has built-in Kotlin support, so the kotlin-android plugin is NOT applied.
// KGP is pinned explicitly so the Compose compiler plugin (same version) matches
// the compiler AGP uses. Keep this in sync with `kotlin` in libs.versions.toml.
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.sonarqube)
}

// Commit resolved dependency versions (gradle.lockfile per project) so a fresh
// checkout, local or Jenkins, resolves exactly the same graph (Sonar text:S8569).
allprojects {
    dependencyLocking {
        lockAllConfigurations()
    }
}

// SonarQube Cloud analysis (step 3 of the pipeline plan). Run explicitly with
// `.\gradlew.bat sonar`; SONAR_TOKEN comes from the environment, never from the repo.
// The scanner picks the Android `:app` debug variant's sources, tests and bytecode.
sonar {
    properties {
        property("sonar.projectKey", "rajpachori_AI-Lab")
        property("sonar.organization", "rajpachori")
        property("sonar.projectName", "Expense Manager")
        property("sonar.sourceEncoding", "UTF-8")
        // New code is held to the Sonar way gate; a red analysis now fails the stage.
        property("sonar.qualitygate.wait", "true")
        // JGit blame on this checkout intermittently throws MissingObjectException;
        // blame is optional metadata, so keep the analysis deterministic without SCM.
        property("sonar.scm.disabled", "true")
        // src/debug holds the Maestro fixture seam only (absent from release builds), so
        // it is test tooling rather than production code for the quality gate.
        property("sonar.exclusions", "**/src/debug/**")
        // Coverage-only exclusion for the two F19 Compose UI files: they stay in Sonar
        // analysis for issues and code smells, but Compose UI cannot run in this project's
        // JVM unit-test setup, so their behaviour is covered by the Maestro flows instead.
        // AppGraph.kt and all pure logic remain counted for new-code coverage.
        property("sonar.coverage.exclusions", "**/ui/tree/TreeScreen.kt,**/ui/components/TreeRow.kt")
    }
}

// Report paths belong to the Android module: the JaCoCo importer matches the
// report against that module's source roots, not the root project's.
val appBuildDir = project(":app").layout.buildDirectory
project(":app") {
    sonar {
        properties {
            property("sonar.junit.reportPaths", appBuildDir.dir("test-results/testDebugUnitTest").get().asFile.absolutePath)
            property(
                "sonar.coverage.jacoco.xmlReportPaths",
                appBuildDir.file("reports/coverage/test/debug/report.xml").get().asFile.absolutePath
            )
        }
    }
}

// Make the analysis self-contained: unit tests run with JaCoCo enabled and the
// coverage XML is generated before the scanner uploads results and coverage.
tasks.named("sonar") {
    dependsOn(":app:createDebugUnitTestCoverageReport")
}
