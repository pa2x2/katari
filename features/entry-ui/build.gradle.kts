import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.compose)
    alias(katari.plugins.spotless)
}

kotlin {
    android {
        namespace = "app.katari.entry.ui"
        androidResources {
            enable = true
        }
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                implementation(projects.core.common)
                implementation(projects.core.domain)
                implementation(projects.core.i18n)
                implementation(projects.core.icons.materialSymbols)
                implementation(projects.core.platform)
                implementation(projects.core.presentationCore)
                implementation(projects.sources.entrySourceApi)

                implementation(libs.compose.multiplatform.runtime)
                implementation(libs.compose.multiplatform.foundation)
                implementation(libs.compose.multiplatform.resources)
                implementation(libs.coil.compose)
            }
        }
    }
}

compose.resources {
    packageOfResClass = "app.katari.entry.ui.resources"
}
