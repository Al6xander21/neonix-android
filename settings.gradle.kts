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
        // GeckoView (motore di Firefox) è pubblicato sul repository di Mozilla
        maven("https://maven.mozilla.org/maven2/")
    }
}

rootProject.name = "NeonixAndroid"
include(":app")
