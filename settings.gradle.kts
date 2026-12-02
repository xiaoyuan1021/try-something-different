pluginManagement {
    repositories {
        val googleMirror = providers.gradleProperty("androidGoogleMirror").orNull
        if (googleMirror != null) maven(googleMirror)
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        val googleMirror = providers.gradleProperty("androidGoogleMirror").orNull
        if (googleMirror != null) maven(googleMirror)
        google()
        mavenCentral()
    }
}

rootProject.name = "TrySomethingDifferent"
include(":app")
include(":shared")
