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

    sourceSets {
        commonMain {
            dependencies {
                api(projects.features.models.artifactStore.api)

                implementation(projects.core.common)
                implementation(libs.kaml)
                implementation(libs.kotlinx.serialization.json)
            }
        }
    }
}
