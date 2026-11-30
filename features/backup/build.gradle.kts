import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)

    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "app.katari.backup"

        // Old backups' reader settings convert to reading modes, which load their labels from i18n's Android resources.
        withHostTest {
            isIncludeAndroidResources = true
        }
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.core.common)
                api(projects.core.platform)
                api(projects.core.domain)
                api(projects.features.entryInteractions.api)
                api(projects.core.i18n)
                // Creators and restorers read and write the database directly, as backups always have.
                api(projects.core.data)

                // A backup destination names itself with an icon the settings and restore lists show.
                api(libs.compose.multiplatform.ui)
                implementation(projects.core.icons.materialSymbols)
                implementation(projects.sources.entrySourceApi)

                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.bundles.serialization)
                implementation(libs.kotlinx.datetime)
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
        optIn.add("kotlinx.serialization.ExperimentalSerializationApi")
    }
}
