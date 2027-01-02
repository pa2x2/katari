package app.katari.gradle.pdfium

import app.katari.gradle.desktop.DesktopTarget
import app.katari.gradle.download.PinnedFile
import app.katari.gradle.extensions.katari
import app.katari.gradle.nativelibrary.SourceArchive
import app.katari.gradle.nativelibrary.androidLibraries
import app.katari.gradle.nativelibrary.desktopLibraries
import app.katari.gradle.nativelibrary.jdkJniHeaders
import app.katari.gradle.nativelibrary.nativeBuildCache
import app.katari.gradle.nativelibrary.nativeBuildTools
import app.katari.gradle.nativelibrary.provisionNativeBuildFiles
import app.katari.gradle.nativelibrary.provisionNativeSdkPackages
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType

/** Compiles the project's bindings to PDFium, whose own library comes built and is shipped beside them. */
fun Project.pdfiumLibraries() {
    val tools = nativeBuildTools()
    val android = mapOf(
        "armeabi-v7a" to pdfiumBuild("android-arm", katari.versions.pdfium.android.arm.sha256.get()),
        "arm64-v8a" to pdfiumBuild("android-arm64", katari.versions.pdfium.android.arm64.sha256.get()),
        "x86_64" to pdfiumBuild("android-x64", katari.versions.pdfium.android.x64.sha256.get()),
    )
    val desktop = DesktopTarget.entries.associateWith { target ->
        val sha256 = when (target) {
            DesktopTarget.LINUX_X64 -> katari.versions.pdfium.linux.x64.sha256
        }
        pdfiumBuild(target.libraryBuild, sha256.get())
    }
    val sdkDirectory = extensions.getByType<KotlinMultiplatformAndroidComponentsExtension>().sdkComponents.sdkDirectory
    val prerequisites = listOf(
        provisionNativeBuildFiles(tools, android.values + desktop.values),
        provisionNativeSdkPackages(listOf("ndk;${tools.ndkVersion}", "cmake;${tools.cmakeVersion}"), sdkDirectory),
    )
    androidLibraries("buildPdfLibrary", tools, { abi -> listOf(android.getValue(abi)) }, prerequisites) {
        description = "Compiles the PDFium bindings for ${abi.get()}."
    }
    val jniHeaders = jdkJniHeaders()
    desktopLibraries("buildPdfLibrary", tools, { target ->
        listOf(desktop.getValue(target))
    }, sdkDirectory, prerequisites) {
        description = "Compiles the PDFium bindings for ${target.get().libraryBuild}."
        this.jniHeaders.set(jniHeaders)
    }
}

/** The release of PDFium built for [platform]. .github/renovate/pin-checksums.sh downloads it from the same address. */
private fun Project.pdfiumBuild(platform: String, sha256: String): SourceArchive {
    val version = katari.versions.pdfium.asProvider().get()
    val releases = "https://github.com/bblanchon/pdfium-binaries/releases/download"
    return SourceArchive(
        cmakeVariable = "PDFIUM_DIR",
        pinned = PinnedFile(
            name = "PDFium for $platform",
            url = "$releases/chromium%2F$version/pdfium-$platform.tgz",
            sha256 = sha256,
            file = nativeBuildCache.resolve("pdfium/pdfium-$version-$platform.tgz"),
        ),
    )
}
