import app.katari.gradle.extensions.androidPlatformJar
import app.katari.gradle.tasks.AndroidStubJarTask

// The Android classes extensions call, for the desktop extension host only: stand-ins copied from Suwayomi's
// AndroidCompat and Katari's androidx.preference model (README.md), over a stub of the SDK's android.jar for every
// class neither covers. Copied sources stay in src/main/java as they were; Katari's own code is in src/main/kotlin.
plugins {
    alias(katari.plugins.kotlin.jvm)
    alias(katari.plugins.spotless)
}

val androidStubJar = tasks.register<AndroidStubJarTask>("androidStubJar") {
    androidJar.set(androidPlatformJar())
    sourceRoots.from("src/main/java", "src/main/kotlin")
    stubJar.set(layout.buildDirectory.file("android-stub/android-stub.jar"))
}
val androidStub = files(androidStubJar)

dependencies {
    // Every Android class the stand-ins don't implement still loads, and throws "Stub!" only when called. Desktop code
    // that names Android classes compiles against the same.
    api(androidStub)
    // The pages extensions' web views run on, which the host hands over with the environment
    api(projects.core.common)

    // The app's libarchive, which me.zhanghai.android.libarchive offers extensions
    implementation(projects.core.archive)
    // The app's decoder and encoder, which app.katari.extension.compat.image offers ImageIO
    implementation(projects.core.image)
    // Draws the pages of android.graphics.pdf.PdfRenderer
    implementation(projects.core.pdf)

    implementation(libs.icu4j)
    implementation(libs.jna)
    implementation(libs.jsoup)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.logcat)
    implementation(libs.rxJava)

    // ImageIO plugins for what BitmapFactory decodes on Android and the JDK can't: CMYK and Adobe JPEGs, and WebP.
    // AVIF, HEIF, JPEG XL and writing WebP come from app.katari.extension.compat.image.
    runtimeOnly(libs.bundles.twelvemonkeys.imageio)

    compileOnly(libs.androidx.annotation)

    testImplementation(libs.bundles.test)
    testRuntimeOnly(libs.junit.platform.launcher)
}

spotless {
    kotlin {
        // Copied Kotlin keeps its upstream formatting, as the copied Java does.
        targetExclude("src/main/java/**")
    }
}
