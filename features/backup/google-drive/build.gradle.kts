import app.katari.gradle.extensions.desktop

// Google Drive as a backup destination: a folder the person names in their Drive, with a folder for each device inside.
// The app signs in with a code (:features:code-sign-in) and asks only for access to the files it makes (drive.file),
// so it never sees the rest of the Drive. Platforms supply only where the sign-in is kept.
plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)

    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "app.katari.backup.googledrive"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.features.backup)
                api(projects.features.codeSignIn)

                implementation(projects.core.icons.materialSymbols)
                implementation(projects.core.metro)
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.serialization.json)
            }
        }
    }
}
