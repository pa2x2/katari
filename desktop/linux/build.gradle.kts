import app.katari.gradle.extensions.generateConstants
import app.katari.gradle.linuxpackage.LinuxLauncherContract

// Linux for the desktop app: what the app asks of the system it runs on, answered through the services Linux desktops
// share, such as the session bus, the desktop portal and X11. Nothing depends on it to compile; the app finds it on its
// class path as it starts.
plugins {
    alias(katari.plugins.kotlin.jvm)
    alias(katari.plugins.spotless)
    alias(libs.plugins.kotlin.serialization)
}

generateConstants(
    "LinuxLauncherContract",
    "app.katari.desktop.linux.application",
    LinuxLauncherContract.constants,
)

dependencies {
    implementation(projects.desktop.system)
    implementation(projects.core.domain)
    implementation(projects.core.i18n)
    implementation(projects.features.appUpdate)
    implementation(projects.features.tts.providers.speechDispatcher)
    implementation(libs.jna)
    implementation(libs.kotlinx.serialization.json)
    // libmpv for the system the app is packaged for, x86_64 Linux, built from the same sources as the Android add-on's
    runtimeOnly(libs.libmpv.linux.x64)

    testImplementation(libs.bundles.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit.platform.launcher)
}
