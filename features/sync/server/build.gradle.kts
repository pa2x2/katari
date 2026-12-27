// The self-hosted synchronization server: an HTTP API over one SQLite database and a folder of files in a data
// directory, serving the protocol of :features:sync:protocol to every device of every account it holds. One artifact
// both serves and carries the recovery command (see app.katari.sync.server.Main).
import app.katari.gradle.syncserver.testOnSyncServerRuntime

plugins {
    alias(katari.plugins.kotlin.jvm)
    alias(katari.plugins.spotless)
    alias(libs.plugins.sqldelight)
    alias(libs.plugins.kotlin.serialization)
    application
}

// The server's own version, shown on its web page and released apart from the apps.
version = "1.5.0"

application {
    applicationName = "katari-sync-server"
    mainClass = "app.katari.sync.server.MainKt"
    // The SQLite driver and libarchive load native libraries, which Java warns about and will block without this grant.
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

testOnSyncServerRuntime()

tasks.test {
    // The tests start the server's code as its start script does.
    jvmArgs(application.applicationDefaultJvmArgs)
}

tasks.jar {
    manifest {
        attributes("Implementation-Version" to project.version)
    }
}

sqldelight {
    databases {
        create("SyncServerDatabase") {
            packageName.set("app.katari.sync.server.storage.sqlite")
            dialect(libs.sqldelight.sqliteDialect338)
        }
    }
}

dependencies {
    implementation(projects.features.sync.protocol)
    // The few kinds of records the web page shows and changes; every other record's payload stays unread.
    implementation(projects.features.sync.records)
    // The editor of local titles shows what is in the files it is sent, as the apps do.
    implementation(projects.sources.localTitleInside)

    implementation(libs.bundles.ktor.server)
    implementation(libs.kotlinx.coroutines.core)
    // The daily check for a newer release reads GitHub's release list.
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.sqldelight.sqliteDriver)
    implementation(libs.bouncycastle.prov)
    // Pictures of local titles, and what other sites know of them, are got from there.
    implementation(libs.okhttp.core)
    // The web page shows an invite as a QR code the app's scanner reads.
    implementation(libs.zxing.core)
    runtimeOnly(libs.slf4j.simple)
    constraints {
        // Ktor brings kotlin-reflect at the Kotlin it was built with; reflection must match the stdlib it runs on.
        implementation(libs.kotlin.reflect)
    }

    testImplementation(libs.bundles.test)
    testImplementation(libs.ktor.server.testHost)
    testRuntimeOnly(libs.junit.platform.launcher)
}

kotlin {
    compilerOptions {
        optIn.add("kotlinx.serialization.ExperimentalSerializationApi")
    }
}
