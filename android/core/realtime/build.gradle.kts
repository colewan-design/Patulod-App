import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/*
 * Live updates for both apps (stack.md §6): the Laravel Reverb connection
 * while an app is open, and Firebase Cloud Messaging pushes while it isn't.
 * Push stays dormant until the app module has its google-services.json.
 */
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.patulod.core.realtime"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    api(project(":core:auth"))
    implementation(libs.pusher.java.client)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.core.ktx)
}
