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
}
