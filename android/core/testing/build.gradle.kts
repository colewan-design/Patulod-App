/*
 * What the apps' tests share: a pretend Komyuter API and a stand-in for the
 * Android Keystore. Only ever a testImplementation.
 */
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.patulod.core.testing"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(project(":core:auth"))
    api(project(":core:database"))
    api(libs.junit)
    api(libs.kotlinx.coroutines.test)
    api(libs.okhttp.mockwebserver)
    api(libs.robolectric)
}
