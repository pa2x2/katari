import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "app.katari.enhancement.provider.anime4k"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                implementation(projects.core.i18n)
                implementation(projects.core.metro)
                implementation(projects.features.enhancement.api)
                implementation(projects.features.enhancement.spi)
            }
        }
    }
}
