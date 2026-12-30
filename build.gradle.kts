// AGP 9 compiles Kotlin itself, so there is no kotlin-android plugin here.
// The classpath entry keeps its Kotlin version equal to the Compose compiler plugin's.
buildscript {
    dependencies {
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
}
