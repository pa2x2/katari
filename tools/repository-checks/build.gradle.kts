// The checks that read the whole repository: where code belongs, the texts and their translations, and generated files.
// They run with spotlessCheck. Apart from the root project, so that changing one doesn't make every module compile again;
// gradle/build-logic/root/build.gradle.kts says how it would.
plugins {
    alias(katari.plugins.repository.checks)
}

dependencies {
    // What indexPlatformApis reads: the app of every platform, and the Android API's desktop stand-ins.
    "platformApi"(projects.app)
    "platformApi"(projects.desktop)
    "platformApiAndroidStandIns"(projects.sources.extensionRuntime.androidCompat)
}
