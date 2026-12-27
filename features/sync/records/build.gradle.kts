// The records both the apps and the server read: what every synced record has in common (its key, how fields are
// stamped, how fields a newer app added are kept) and the payloads of the few kinds the server's page shows and
// writes. Every other kind's payload is the app's alone (:features:sync:client), and the server only stores it. Plain
// JVM modules, such as the server, consume its desktop target.
import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)

    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        namespace = "app.katari.sync.records"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.features.sync.protocol)
                api(projects.sources.localTitle)

                implementation(libs.okio)
            }
        }
    }

    compilerOptions {
        optIn.add("kotlinx.serialization.ExperimentalSerializationApi")
        optIn.add("kotlin.uuid.ExperimentalUuidApi")
    }
}
