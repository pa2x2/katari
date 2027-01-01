import app.katari.gradle.extensions.compileSharedCodeAgainstAndroidApi
import app.katari.gradle.extensions.desktop

// What runs the code of extensions written for Android, on every platform that can: loading the classes of apks, the
// services they look up through Injekt, and their settings as the shared preferences and preference screens they expect.
// The rest of the app knows it by the contracts of :sources:extension-runtime, so a platform that can't run such code
// leaves this module out.
plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)

    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "app.katari.extension.android"

        // TODO(antsy): Remove when https://youtrack.jetbrains.com/issue/KT-83319 is resolved
        withHostTest { }
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.sources.extensionRuntime)

                implementation(projects.core.common)
                implementation(projects.core.data)
                implementation(projects.core.domain)
                implementation(projects.core.metro)
                implementation(projects.core.platform)
                implementation(projects.features.entryInteractions.api)
                implementation(projects.sources.aniyomiSourceApi)
                implementation(projects.sources.entrySourceApi)
                implementation(projects.sources.sourceApi)
                implementation(projects.sources.sourceCompat)

                implementation(libs.bundles.serialization)
                implementation(libs.injekt)
                implementation(libs.kotlinx.coroutines.core)
            }
        }
        getByName("desktopMain") {
            dependencies {
                // The Android classes extensions and this code run on
                implementation(projects.sources.extensionRuntime.androidCompat)
            }
        }
        commonTest {
            dependencies {
                implementation(projects.core.testFixtures)
                implementation(libs.bundles.test)
                implementation(libs.kotlinx.coroutines.test)
                runtimeOnly(libs.junit.platform.launcher)
            }
        }
    }

    compilerOptions {
        // Extensions are handed the app's ProtoBuf instance
        optIn.add("kotlinx.serialization.ExperimentalSerializationApi")
    }
}

compileSharedCodeAgainstAndroidApi()
