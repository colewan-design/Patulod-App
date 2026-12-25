import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

/*
 * Push notifications switch on when this app's google-services.json, from the
 * Firebase console, sits next to this file. Register both application IDs
 * there (the release one and the ".debug" one). Without it the app builds and
 * runs as before: live updates over Reverb while it's open, no pushes.
 */
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
} else {
    logger.warn("Komyuter: no google-services.json in ${project.name}, so push notifications are off.")
}

/*
 * Passenger rides ("Patulod" in the app) are built but stay off in release
 * builds until the transport permit and insurance are verified (stack.md §13).
 * Debug builds show them. `-Ppatulod.rides=true|false` overrides either.
 */
val ridesOverride: Boolean? = providers.gradleProperty("patulod.rides").orNull?.toBooleanStrictOrNull()

/*
 * Where the Komyuter API lives. Debug builds reach `php artisan serve --port=8100`
 * on this computer through the emulator's alias for it (10.0.2.2). On a phone, pass
 * `-Ppatulod.apiUrl=http://<this computer's LAN address>:8100/api/v1/`. Release
 * builds use production, https://komyuter.com/api/v1/, unless told otherwise.
 */
val apiUrl: String? = providers.gradleProperty("patulod.apiUrl").orNull

/*
 * `-Ppatulod.website=true` makes the APK komyuter.com offers for download
 * (deploy/publish-apps.sh): real phones' processors only, and native code
 * compressed, so it's a fraction of the size. Google Play does both itself.
 * It also updates itself (update/AppUpdates.kt), which needs src/website's
 * manifest. Never send Google Play a build with this on: it doesn't allow that.
 */
val forWebsite: Boolean = providers.gradleProperty("patulod.website").orNull.toBoolean()

/*
 * Release signing with the upload key Google Play knows. keystore.properties,
 * next to settings.gradle.kts and ignored by git, says where it is:
 *
 *   storeFile=C:/Users/you/.android/komyuter-upload.jks
 *   storePassword=...
 *   keyAlias=upload
 *   keyPassword=...
 *
 * Without that file, release builds come out unsigned and can't be installed.
 */
val keystore: Properties? = rootProject.file("keystore.properties").takeIf { it.exists() }?.let { file ->
    Properties().apply { file.inputStream().use { load(it) } }
}

android {
    namespace = "com.patulod.customer"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.komyuter.customer"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "0.3.0"
        buildConfigField("boolean", "SELF_UPDATE", "$forWebsite")
        if (forWebsite) ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        if (keystore != null) {
            create("upload") {
                storeFile = file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            buildConfigField("boolean", "RIDES_ENABLED", "${ridesOverride ?: true}")
            buildConfigField("String", "API_BASE_URL", "\"${apiUrl ?: "http://10.0.2.2:8100/api/v1/"}\"")
        }
        release {
            signingConfig = signingConfigs.findByName("upload")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("boolean", "RIDES_ENABLED", "${ridesOverride ?: false}")
            buildConfigField("String", "API_BASE_URL", "\"${apiUrl ?: "https://komyuter.com/api/v1/"}\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    if (forWebsite) packaging { jniLibs.useLegacyPackaging = true }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

if (forWebsite) {
    androidComponents {
        onVariants { it.sources.manifests.addStaticManifestFile("src/website/AndroidManifest.xml") }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:auth"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:maps"))
    implementation(project(":core:motorcycle3d"))
    implementation(project(":core:realtime"))
    implementation(project(":feature:messaging"))
    implementation(project(":feature:photos"))
    implementation(project(":feature:account"))
    implementation(project(":core:database"))
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(project(":core:testing"))
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
