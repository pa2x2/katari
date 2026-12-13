import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        namespace = "app.katari.model.builder"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                implementation(libs.kaml)
                implementation(libs.kotlinx.serialization.json)
            }
        }
    }
}
