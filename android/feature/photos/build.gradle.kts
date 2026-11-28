import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/*
 * Photos on errands (plan §4, steps 1 and 7), shared by both apps: taking or
 * choosing one, shrinking it for mobile data, sending it, and showing the
 * photos an errand already has. Images come from the API with the person's
 * token, so they never sit at a public address.
 */
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.patulod.feature.photos"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    api(project(":core:auth"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
}
