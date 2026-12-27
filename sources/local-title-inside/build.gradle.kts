// Reads what a local title's archives and epubs say inside: the pages and cover of a comic or book, its `ComicInfo.xml` and
// an epub's own description. The apps read the files in their storage with it and the sync server those it is sent. PDFs
// aren't here, since the library that reads them isn't there for every machine the server runs on. Plain JVM modules,
// such as the server, consume its desktop target.
import app.katari.gradle.extensions.desktop
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)
}

kotlin {
    android {
        namespace = "app.katari.localtitle.inside"
    }
    desktop()

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    dependencies {
        api(projects.sources.localTitle)
        api(projects.sources.entrySourceApi)
        api(projects.core.archive)
        api(projects.core.coreMetadata)

        implementation(projects.core.common)

        implementation(libs.xmlutil.serialization)
        implementation(libs.jsoup)
    }

    sourceSets {
        androidMain {
            dependencies {
                implementation(libs.xmlutil.core)
            }
        }
        getByName("desktopMain") {
            dependencies {
                implementation(libs.xmlutil.core.multiplatform)
            }
        }
        getByName("desktopTest") {
            dependencies {
                implementation(libs.bundles.test)
                runtimeOnly(libs.junit.platform.launcher)
            }
        }
    }
}
