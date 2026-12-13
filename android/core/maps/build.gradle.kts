import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/*
 * The live map under the tracking screens (stack.md §7, Maps): Mapbox streets
 * with the road route between the pickup and the drop-off, from the Mapbox
 * Directions API. Without a token it falls back to the drawn RoutePreview, so
 * the apps still build and run for anyone who has not set one up.
 */
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

/*
 * The Mapbox public token (pk.…), from the first of: the Gradle property
 * MAPBOX_ACCESS_TOKEN (-P, or ~/.gradle/gradle.properties), the environment
 * variable of the same name, or MAPBOX_ACCESS_TOKEN= in android/local.properties.
 * Keep it out of version control; local.properties is already ignored.
 */
val mapboxToken: String = providers.gradleProperty("MAPBOX_ACCESS_TOKEN")
    .orElse(providers.environmentVariable("MAPBOX_ACCESS_TOKEN"))
    .orElse(
        providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.map { text ->
            Properties().apply { load(text.reader()) }.getProperty("MAPBOX_ACCESS_TOKEN").orEmpty()
        },
    )
    .getOrElse("")
    .trim()

if (mapboxToken.isEmpty()) {
    logger.warn("Komyuter: no MAPBOX_ACCESS_TOKEN, so the tracking screens show the drawn route instead of a map.")
}

android {
    namespace = "com.patulod.core.maps"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        // The Maps SDK reads this resource by name; RouteMap and Directions read it too.
        resValue("string", "mapbox_access_token", mapboxToken)
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        resValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    api(project(":core:designsystem"))

    implementation(libs.mapbox.maps)
    implementation(libs.mapbox.maps.compose)
    implementation(libs.androidx.core.ktx)
    // Place search answers are read as plain JSON trees; no generated serializers needed.
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
