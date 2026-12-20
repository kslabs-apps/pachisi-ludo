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
    }
}

rootProject.name = "ks-ludo"

// Generic KS-Suite helpers, from the pinned submodule (com.ks:utility) and the shared updater.
includeBuild("ks-utility/kotlin")
includeBuild("ks-utility/kotlin/utility-app-update-ui")

// The rules of the game (plain Kotlin, no Android) and the phone app.
include(":shared")
include(":mobile:android")
