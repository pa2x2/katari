import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.compose)
    alias(katari.plugins.spotless)
}

kotlin {
    android {
        namespace = "app.katari.enhancement.ui"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.features.enhancement.api)

                implementation(projects.features.entryInteractions.api)
                implementation(projects.features.entryViewerSettingsUi)
                implementation(projects.features.models.artifactStore.ui)
                implementation(projects.core.common)
                implementation(projects.core.domain)
                implementation(projects.core.image)
                implementation(projects.core.presentationCore)
                implementation(libs.compose.multiplatform.runtime)
                implementation(libs.compose.multiplatform.foundation)
            }
        }
    }
}
