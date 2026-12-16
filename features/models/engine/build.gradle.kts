import app.katari.gradle.extensions.desktop
import app.katari.gradle.ncnn.ncnnLibraries

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)

    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "app.katari.model.engine"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                implementation(projects.core.common)
                implementation(projects.core.metro)
                implementation(projects.core.platform)
                implementation(libs.kotlinx.coroutines.core)
            }
        }
        getByName("desktopMain") {
            dependencies {
                implementation(libs.jna)
            }
        }
    }
}

ncnnLibraries()
