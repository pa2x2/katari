import app.katari.gradle.Config

// Tells the release build of new releases through Firebase Cloud Messaging. FOSS builds leave it out.
plugins {
    alias(katari.plugins.android.library)
    alias(katari.plugins.spotless)

    alias(libs.plugins.metro)
}

android {
    namespace = "app.katari.appupdate.push.firebase"

    defaultConfig {
        // The resources Firebase starts from. Without them it stays off.
        Config.firebaseApp?.let {
            resValue("string", "google_api_key", it.apiKey)
            resValue("string", "google_app_id", it.appId)
            resValue("string", "project_id", it.projectId)
        }
    }

    buildFeatures {
        resValues = true
    }
}

dependencies {
    implementation(projects.core.common)
    implementation(projects.core.metro)
    implementation(projects.features.appUpdate)
    implementation(libs.firebase.messaging)
    implementation(libs.kotlinx.coroutines.play.services)
}
