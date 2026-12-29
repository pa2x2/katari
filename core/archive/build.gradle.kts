import app.katari.gradle.extensions.desktop
import app.katari.gradle.libarchive.libarchiveLibrary

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)

    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        namespace = "app.katari.core.archive"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.core.common)
                implementation(libs.jsoup)
            }
        }
        androidMain {
            dependencies {
                implementation(libs.archive)
            }
        }
        getByName("desktopMain") {
            dependencies {
                // Libarchive's functions take its pointers
                api(libs.jna)
            }
        }
    }

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
}

libarchiveLibrary()
