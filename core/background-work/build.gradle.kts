import app.katari.gradle.extensions.desktop

// Work the app runs in the background: how features ask for it and describe a run, the engine a platform without a
// system scheduler runs it on, and Android's WorkManager.
plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "app.katari.core.work"

        withHostTest {
            isIncludeAndroidResources = true
        }
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.core.platform)
                api(libs.kotlinx.coroutines.core)
                api(libs.okio)

                implementation(projects.core.common)
                implementation(projects.core.metro)
                implementation(libs.bundles.serialization)
            }
        }
        androidMain {
            dependencies {
                api(libs.androidx.work)

                implementation(libs.androidx.core)
                implementation(libs.kotlinx.coroutines.guava)
            }
        }
        commonTest {
            dependencies {
                implementation(libs.bundles.test)
                implementation(libs.kotlinx.coroutines.test)
                runtimeOnly(libs.junit.platform.launcher)
            }
        }
        getByName("androidHostTest") {
            dependencies {
                implementation(libs.androidx.work.testing)
                implementation(libs.junit4)
                implementation(libs.robolectric)
                runtimeOnly(libs.junit.vintage)
            }
        }
    }

    compilerOptions {
        optIn.add("kotlin.uuid.ExperimentalUuidApi")
    }
}
