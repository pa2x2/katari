import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.compose)
    alias(katari.plugins.spotless)
}

kotlin {
    android {
        namespace = "app.katari.image.enhancement.ui"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.features.imageEnhancement.api)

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
