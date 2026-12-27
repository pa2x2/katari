// What a title's folder in the local source means, the same for the apps, which read such folders, and the sync server,
// which makes them: the files that are chapters, how those are named, ordered, numbered and grouped, the tracks beside a
// video, and what `details.json` can say. It opens no file, so whoever has the files reads what is inside them. Plain
// JVM modules, such as the server, consume its desktop target.
import app.katari.gradle.extensions.desktop
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)

    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        namespace = "app.katari.localtitle"
    }
    desktop()

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    dependencies {
        api(projects.sources.entrySourceApi)
        api(projects.core.common)
        api(libs.kotlinx.datetime)
        api(libs.kotlinx.serialization.json)

        implementation(projects.features.language.api)
    }

    compilerOptions {
        optIn.add("kotlinx.serialization.ExperimentalSerializationApi")
    }
}
