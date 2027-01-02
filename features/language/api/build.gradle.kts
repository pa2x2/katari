import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)
}

kotlin {
    android {
        namespace = "app.katari.language.api"
    }

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    dependencies {
        // Languages kept in a preference
        api(projects.core.common)
    }
}
