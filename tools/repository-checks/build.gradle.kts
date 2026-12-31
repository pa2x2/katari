// The checks that read the whole repository: where code belongs, the texts and their translations, and generated files.
// They run with spotlessCheck. Apart from the root project, so that changing one doesn't make every module compile again;
// gradle/build-logic/root/build.gradle.kts says how it would.
plugins {
    alias(katari.plugins.repository.checks)
}

dependencies {
    // What indexPlatformApis reads: each app's libraries, and the Android API's desktop stand-ins.
    "platformApiDesktop"(projects.desktop)
    // JCEF, which desktop code compiles against and the JetBrains Runtime carries, so no library of the app has it
    "platformApiDesktop"(libs.jcef)
    "platformApiAndroid"(projects.app)
    "platformApiAndroidStandIns"(projects.sources.extensionRuntime.androidCompat)
}
