import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.compose)
    alias(katari.plugins.spotless)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "app.katari.entry.translation.ui"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.core.domain)
                api(projects.core.platform)
                api(projects.features.entryInteractions.api)
                api(projects.features.models.artifactStore.api)
                api(projects.features.textRecognition.api)
                api(projects.features.translation.api)

                implementation(projects.core.i18n)
                implementation(projects.core.icons.materialSymbols)
                implementation(projects.core.metro)
                implementation(projects.core.platformPresentation)
                implementation(projects.core.presentationCore)
                implementation(projects.features.language.api)
                implementation(projects.features.models.artifactStore.ui)
                implementation(projects.features.textRecognition.ui)
                implementation(projects.features.translation.ui)

                implementation(libs.androidx.lifecycle.runtimeCompose)
                implementation(libs.compose.multiplatform.runtime)
                implementation(libs.compose.multiplatform.foundation)
            }
        }
    }
}
