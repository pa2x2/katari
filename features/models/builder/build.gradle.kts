import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "app.katari.model.builder"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.features.models.artifactStore.api)

                implementation(libs.kaml)
                implementation(libs.kotlinx.serialization.json)
            }
        }
    }
}
