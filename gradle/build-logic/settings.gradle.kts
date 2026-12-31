pluginManagement {
    repositories {
        // Google's copy of Maven Central: GitHub's shared runners get Too Many Requests from Maven Central itself, which
        // stays last for a release the copy hasn't picked up yet
        maven(url = "https://maven-central.storage-download.googleapis.com/maven2/")
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    @Suppress("UnstableApiUsage")
    repositories {
        google()
        maven(url = "https://maven-central.storage-download.googleapis.com/maven2/")
        gradlePluginPortal()
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("../libs.versions.toml"))
        }
        create("katari") {
            from(files("../katari.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"
include(":root", ":settings")
