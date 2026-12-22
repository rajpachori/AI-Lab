import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktlint)
}

// Release signing (Step 7, D125). app/key.properties is git-ignored and never committed.
// A one-off build may pass the same four values in EM_RELEASE_* environment variables
// instead (docs/release.md). Without either, assembleRelease writes an unsigned APK that
// tools/release.ps1 refuses.
val releaseSigningFile = rootProject.file("key.properties")
val releaseSigning = Properties()
if (releaseSigningFile.isFile) {
    releaseSigningFile.inputStream().use { releaseSigning.load(it) }
}

fun releaseSigningValue(key: String, envName: String): String? {
    val fromFile = releaseSigning.getProperty(key)
    if (!fromFile.isNullOrBlank()) return fromFile
    val fromEnv = System.getenv(envName)
    return if (fromEnv.isNullOrBlank()) null else fromEnv
}

val releaseStoreFile = releaseSigningValue("storeFile", "EM_RELEASE_STORE_FILE")
val releaseStorePassword = releaseSigningValue("storePassword", "EM_RELEASE_STORE_PASSWORD")
val releaseKeyAlias = releaseSigningValue("keyAlias", "EM_RELEASE_KEY_ALIAS")
val releaseKeyPassword = releaseSigningValue("keyPassword", "EM_RELEASE_KEY_PASSWORD")
val hasReleaseSigning = listOf(
    releaseStoreFile,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword
).all { it != null }

android {
    namespace = "com.rajpachori.expensemanager"
    // Compose 1.13 (BOM 2026.11.01) requires API 37.1+; minor levels use compileSdkMinor.
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.rajpachori.expensemanager"
        minSdk = 26
        targetSdk = 37
        versionCode = 54
        versionName = "0.17.17"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // JaCoCo unit-test coverage report for SonarQube (step 3). Debug only;
            // release stays untouched.
            enableUnitTestCoverage = true
        }
        release {
            // Signed only when key.properties or the EM_RELEASE_* variables supply a key;
            // tools/release.ps1 then verifies the APK signature with apksigner.
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            // Keep release builds obfuscated (Sonar kotlin:S7204). Debug is the
            // sideloaded build and is unaffected.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    lint {
        // Errors fail the build; warnings only appear in the report. A "a newer Compose
        // BOM exists" warning must never block a release, and the warnings this project
        // already had are frozen in lint-baseline.xml below.
        abortOnError = true
        warningsAsErrors = false

        // Freeze what v0.17.16 already contained (19 UseKtx style suggestions and three
        // TLS-trust warnings inside the PdfBox bundled jars, neither of which is ours to
        // fix here). Only new findings fail, which is what makes the gate adoptable.
        baseline = file("lint-baseline.xml")

        // Dependency-update advice belongs to a bot (step 4 of the pipeline plan), not to
        // a correctness gate: these three fire on every run and block nothing.
        disable += "AndroidGradlePluginVersion"
        disable += "GradleDependency"
        disable += "NewerVersionAvailable"
    }

    ktlint {
        // Pinned so a formatting gate does not change under us (see the catalog comment).
        version.set(libs.versions.ktlintCli.get())
        // Keep the console report: /verify and CI read it, the XML is for tools.
        outputToConsole.set(true)
        outputColorName.set("RED")
        // The formatter owns layout; lint owns correctness. Both are in /verify.
        ignoreFailures.set(false)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.pdfbox.android)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
