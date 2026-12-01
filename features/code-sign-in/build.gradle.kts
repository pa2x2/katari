import app.katari.gradle.extensions.desktop

// Signing in to an online account by entering a code on the account's own page (OAuth 2.0 device authorization,
// RFC 8628), the same on every platform: no browser hand-off back into the app and no platform sign-in library. Each
// service that signs in this way (cloud storage for backups) brings its own addresses, client and scopes.
plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)

    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "app.katari.codesignin"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.core.common)
                api(libs.okhttp.core)

                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.serialization.json)
            }
        }
    }
}
