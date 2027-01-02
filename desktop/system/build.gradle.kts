import app.katari.gradle.Config
import app.katari.gradle.desktoppackage.LauncherContract
import app.katari.gradle.extensions.generateConstants

// What the desktop app needs of the operating system it runs on: the DesktopSystem interface and the contracts it hands
// out. The app knows its system only through them; each system implements them in a module of its own, such as
// :desktop:linux, which the build puts on the app's class path for the system it builds for.
plugins {
    alias(katari.plugins.kotlin.jvm)
    alias(katari.plugins.spotless)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

generateConstants("LauncherContract", "app.katari.desktop.application", LauncherContract.constants)
generateConstants("DesktopBuildType", "app.katari.desktop.application", mapOf("IS_RELEASE" to Config.desktopRelease))

dependencies {
    api(projects.appUi)
    api(projects.core.common)
    api(projects.core.platform)
    api(projects.core.presentationCore)
    api(projects.features.entryInteractions.api)
    api(projects.features.translation.providers.serverConnection)
    api(projects.features.tts.spi)
    api(projects.features.videoEngine.mpv)
    api(libs.coil.core)
    api(libs.kotlinx.coroutines.core)

    implementation(projects.core.i18n)
    implementation(projects.core.metro)
    implementation(libs.kotlinx.serialization.json)
}
