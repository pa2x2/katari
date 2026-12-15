import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.compose)
    alias(katari.plugins.spotless)

    alias(libs.plugins.metro)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        namespace = "app.katari.image.enhancement.provider.sdwebui"

        withHostTest { }
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                implementation(projects.core.common)
                implementation(projects.core.i18n)
                implementation(projects.core.image)
                implementation(projects.core.metro)
                implementation(projects.core.icons.materialSymbols)
                implementation(projects.core.presentationCore)
                implementation(projects.features.imageEnhancement.api)
                implementation(projects.features.imageEnhancement.spi)
                implementation(projects.features.models.artifactStore.api)
                implementation(projects.features.models.image)
                implementation(projects.features.translation.providers.serverConnection)
                implementation(libs.compose.multiplatform.runtime)
                implementation(libs.compose.multiplatform.ui)
                implementation(libs.metrox.viewmodel.compose)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.okhttp.core)
                implementation(libs.okio)
            }
        }
    }
}
