pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "mileage-tracker"
include(":shared", ":ui", ":desktopApp")

// -PdesktopOnly builds and tests everything but the Android application, on a computer without the Android SDK.
if (!providers.gradleProperty("desktopOnly").isPresent) include(":androidApp")
