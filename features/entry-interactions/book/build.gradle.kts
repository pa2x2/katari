import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.compose)
    alias(katari.plugins.spotless)
    alias(libs.plugins.kotlin.serialization)

    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "app.katari.entry.interactions.book"
        // The shared tests also run on the Android host, where the reading modes load their names from i18n's Android
        // resources.
        withHostTest {
            isIncludeAndroidResources = true
        }
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.sources.bookApi)
                api(projects.core.domain)
                api(projects.features.entryInteractions.spi)
                api(projects.features.entryViewerSettingsApi)
                api(libs.kotlinx.coroutines.core)

                implementation(projects.core.common)
                implementation(projects.core.image)
                implementation(projects.core.metro)
                implementation(projects.core.pdf)
                implementation(projects.core.platform)
                implementation(projects.features.entryUi)
                implementation(projects.features.entryViewerChromeUi)
                implementation(projects.features.entryViewerSettingsUi)
                implementation(projects.core.i18n)
                implementation(projects.core.platformPresentation)
                implementation(projects.core.icons.materialSymbols)
                implementation(projects.features.language.api)
                implementation(projects.core.presentationCore)
                implementation(projects.sources.sourceLocal)
                // The automatic translation setting asks the translation host whether an engine is ready.
                implementation(projects.features.translation.api)
                implementation(projects.features.translation.ui)
                implementation(projects.features.tts.api)
                implementation(projects.features.tts.ui)
                implementation(libs.brotli.dec)
                implementation(libs.bundles.serialization)
                implementation(libs.androidx.lifecycle.viewmodel)
                implementation(libs.androidx.lifecycle.viewmodelSavedstate)
                implementation(libs.compose.multiplatform.animation)
                implementation(libs.compose.multiplatform.foundation)
                implementation(libs.compose.multiplatform.navigationEvent)
                implementation(libs.compose.multiplatform.runtime)
                implementation(libs.compose.multiplatform.ui)
                implementation(libs.jsoup)
            }
        }
        androidMain {
            dependencies {
                implementation(projects.core.telemetry)

                implementation(libs.androidx.activity.compose)
                implementation(libs.androidx.compose.foundation)
                implementation(libs.androidx.core)
                implementation(libs.androidx.fragment)
                implementation(libs.androidsvg)
            }
        }
        getByName("desktopMain") {
            dependencies {
                // The reader's retained sessions, kept by the screen that shows it
                implementation(libs.metrox.viewmodel.compose)
            }
        }
        commonTest {
            dependencies {
                implementation(libs.bundles.test)
                implementation(libs.kotlinx.coroutines.test)
                implementation(kotlin("test"))
                runtimeOnly(libs.junit.platform.launcher)
            }
        }
        getByName("androidHostTest") {
            dependencies {
                implementation(libs.unifile)
                implementation(libs.junit4)
                implementation(libs.robolectric)
                runtimeOnly(libs.junit.vintage)
            }
        }
    }
}

// A source set's dependency block cannot configure a catalog dependency. Named as an AAR, which Gradle can't tell
// without metadata.
dependencies {
    "androidMainImplementation"(libs.image.decoder) {
        artifact { type = "aar" }
    }
}

tasks.withType<Test>().configureEach {
    // MockK/Byte Buddy instruments the test JVM, which is incompatible with class-data sharing.
    jvmArgs("-XX:+EnableDynamicAgentLoading", "-Xshare:off")
}
