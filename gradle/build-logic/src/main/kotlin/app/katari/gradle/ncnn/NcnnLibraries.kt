package app.katari.gradle.ncnn

import app.katari.gradle.download.PinnedFile
import app.katari.gradle.extensions.katari
import app.katari.gradle.nativelibrary.SourceArchive
import app.katari.gradle.nativelibrary.androidLibraries
import app.katari.gradle.nativelibrary.jdkJniHeaders
import app.katari.gradle.nativelibrary.linuxLibrary
import app.katari.gradle.nativelibrary.nativeBuildCache
import app.katari.gradle.nativelibrary.nativeBuildTools
import app.katari.gradle.nativelibrary.provisionNativeBuildFiles
import app.katari.gradle.nativelibrary.provisionNativeSdkPackages
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType

fun Project.ncnnLibraries() {
    val tools = nativeBuildTools()
    val sources = listOf(ncnnSource())
    val sdkDirectory = extensions.getByType<KotlinMultiplatformAndroidComponentsExtension>().sdkComponents.sdkDirectory
    val prerequisites = listOf(
        provisionNativeBuildFiles(tools, sources),
        provisionNativeSdkPackages(listOf("ndk;${tools.ndkVersion}", "cmake;${tools.cmakeVersion}"), sdkDirectory),
    )
    androidLibraries("buildNcnnLibrary", tools, { sources }, prerequisites) {
        description = "Compiles the ncnn library for ${abi.get()}."
    }
    val jniHeaders = jdkJniHeaders()
    linuxLibrary("buildNcnnLibraryLinuxX64", tools, sources, sdkDirectory, prerequisites) {
        description = "Compiles the ncnn library for x86_64 Linux."
        this.jniHeaders.set(jniHeaders)
    }
}

private fun Project.ncnnSource(): SourceArchive {
    val version = katari.versions.ncnn.asProvider().get()
    return SourceArchive(
        cmakeVariable = "NCNN_SOURCE_DIR",
        pinned = PinnedFile(
            name = "the ncnn source",
            url = "https://github.com/Tencent/ncnn/releases/download/$version/ncnn-$version-full-source.zip",
            sha256 = katari.versions.ncnn.sha256.get(),
            file = nativeBuildCache.resolve("ncnn/ncnn-$version-full-source.zip"),
        ),
    )
}
