import app.katari.gradle.extensions.desktop
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        namespace = "app.katari.enhancement.api"
    }
    desktop()

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    dependencies {
        api(projects.core.i18n)
        api(projects.features.models.artifactStore.api)
        api(projects.features.models.image)
        api(libs.kotlinx.coroutines.core)
        api(libs.kotlinx.serialization.json)
    }
}
