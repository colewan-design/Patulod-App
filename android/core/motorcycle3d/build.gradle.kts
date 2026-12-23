import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/*
 * Riders' motorcycles in 3D: the models from komyuter-motorcycle-assets, drawn with
 * Filament, painted in the colour the rider gave and posed like a studio shot.
 * Only the Yamaha Aerox 155 is modelled so far; every other motorcycle keeps the
 * drawn scooter (PatulodArt.Scooter), so nobody is shown a bike they won't see.
 *
 * The GLBs and catalog.json under src/main/assets/motorcycles come from
 * `python komyuter-motorcycle-assets/scripts/export_app_assets.py`; don't edit them here.
 */
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.patulod.core.motorcycle3d"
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
    api(project(":core:designsystem"))

    // Filament's AARs carry their own consumer ProGuard rules for the classes JNI reaches.
    implementation(libs.filament.android)
    implementation(libs.filament.gltfio)
    implementation(libs.filament.utils)
    implementation(libs.androidx.core.ktx)

    testImplementation(libs.junit)
}
