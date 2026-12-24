package app.katari.gradle.ncnn

import app.katari.gradle.download.PinnedFile
import app.katari.gradle.emulatorAbis
import app.katari.gradle.extensions.katari
import app.katari.gradle.nativelibrary.BuildAndroidLibraryTask
import app.katari.gradle.nativelibrary.BuildNativeLibraryTask
import app.katari.gradle.nativelibrary.SourceArchive
import app.katari.gradle.nativelibrary.linuxLibrary
import app.katari.gradle.nativelibrary.nativeBuildCache
import app.katari.gradle.nativelibrary.nativeBuildTools
import app.katari.gradle.nativelibrary.provisionNativeBuildFiles
import app.katari.gradle.nativelibrary.provisionNativeSdkPackages
import app.katari.gradle.releasedAbis
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import java.io.File

fun Project.ncnnLibraries() {
    val tools = nativeBuildTools()
    val sources = listOf(ncnnSource())
    val androidComponents = extensions.getByType<KotlinMultiplatformAndroidComponentsExtension>()
    val sdkDirectory = androidComponents.sdkComponents.sdkDirectory
    val prerequisites = listOf(
        provisionNativeBuildFiles(tools, sources),
        provisionNativeSdkPackages(listOf("ndk;${tools.ndkVersion}", "cmake;${tools.cmakeVersion}"), sdkDirectory),
    )
    val minSdk = katari.versions.android.sdk.min.get().toInt()

    val androidLibraries = (releasedAbis + emulatorAbis).map { abi ->
        tasks.register<BuildAndroidLibraryTask>("buildNcnnLibrary${abi.taskNamePart()}") {
            description = "Compiles the ncnn library for $abi."
            dependsOn(prerequisites)
            this.sources.set(layout.projectDirectory.dir("src/cpp"))
            sourceArchives.set(sources)
            cmakeVersion.set(tools.cmakeVersion)
            this.sdkDirectory.set(sdkDirectory)
            this.abi.set(abi)
            ndkVersion.set(tools.ndkVersion)
            this.minSdk.set(minSdk)
            outputDirectory.set(layout.buildDirectory.dir("nativeLibrary/android/$abi"))
        }
    }
    androidComponents.onVariants { variant ->
        androidLibraries.forEach { library ->
            variant.sources.jniLibs?.addGeneratedSourceDirectory(library, BuildNativeLibraryTask::outputDirectory)
        }
    }

    val javaHome = providers.systemProperty("java.home")
    linuxLibrary("buildNcnnLibraryLinuxX64", tools, sources, sdkDirectory, prerequisites) {
        description = "Compiles the ncnn library for x86_64 Linux."
        jniHeaders.set(layout.dir(javaHome.map { File(it, "include") }))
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

private fun String.taskNamePart(): String = split('-', '_').joinToString("") {
    it.replaceFirstChar(Char::uppercaseChar)
}
