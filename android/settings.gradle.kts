pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // The Mapbox Maps SDK. Public since 11.x: no download token needed.
        maven {
            url = uri("https://api.mapbox.com/downloads/v2/releases/maven")
            content { includeGroupByRegex("com\\.mapbox.*") }
        }
    }
}

rootProject.name = "patulod"

/*
 * Two apps, one build (stack.md §7).
 *
 * The customer app and the rider app are separate applications with separate
 * application IDs, listings and credentials. They share the design system and
 * the domain model through library modules, so an errand looks and reads the
 * same on both sides of it.
 */
include(":app-customer")
include(":app-rider")

include(":core:auth")
include(":core:database")
include(":core:designsystem")
include(":core:maps")
include(":core:model")
include(":core:motorcycle3d")
include(":core:network")
include(":core:realtime")
include(":core:testing")
include(":feature:messaging")
include(":feature:photos")
include(":feature:account")
