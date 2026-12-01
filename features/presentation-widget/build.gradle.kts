import app.katari.gradle.mascot.GeneratePonVectorDrawablesTask

plugins {
    alias(katari.plugins.android.library)
    alias(katari.plugins.compose)

    alias(katari.plugins.spotless)
    alias(libs.plugins.metro)
}

android {
    namespace = "tachiyomi.presentation.widget"
}

// A widget can only draw resources: Pon's still drawings from assets/mascot become vector drawables
val generatePonVectorDrawables = tasks.register<GeneratePonVectorDrawablesTask>("generatePonVectorDrawables") {
    drawings.from(layout.settingsDirectory.files("assets/mascot/head/asleep.svg", "assets/mascot/icon/pon-40.svg"))
}

androidComponents.onVariants { variant ->
    variant.sources.res?.addGeneratedSourceDirectory(
        generatePonVectorDrawables,
        GeneratePonVectorDrawablesTask::resourceDirectory,
    )
}

dependencies {
    implementation(projects.core.common)
    implementation(projects.core.metro)
    implementation(projects.core.domain)
    implementation(projects.core.presentationCore)
    api(projects.core.i18n)

    implementation(libs.androidx.glance.appWidget)
    implementation(libs.material)

    implementation(libs.kotlinx.datetime)

    implementation(libs.coil.core)
}
