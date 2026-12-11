import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.compose)
    alias(katari.plugins.spotless)
}

kotlin {
    android {
        namespace = "app.katari.subtitlesearch.ui"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.features.subtitleSearch.api)

                implementation(projects.core.platformPresentation)
                implementation(projects.core.presentationCore)
                implementation(libs.compose.multiplatform.runtime)
                implementation(libs.compose.multiplatform.foundation)
                implementation(libs.kotlinx.coroutines.core)
            }
        }
    }
}
