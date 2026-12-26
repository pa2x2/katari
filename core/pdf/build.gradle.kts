import app.katari.gradle.extensions.desktop
import app.katari.gradle.pdfium.pdfiumLibraries

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)
}

kotlin {
    android {
        namespace = "app.katari.core.pdf"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.core.common)
            }
        }
        getByName("desktopMain") {
            dependencies {
                implementation(libs.jna)
            }
        }
        getByName("desktopTest") {
            dependencies {
                implementation(libs.bundles.test)
                implementation(kotlin("test"))
                runtimeOnly(libs.junit.platform.launcher)
            }
        }
    }
}

pdfiumLibraries()
