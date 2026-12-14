package app.katari.gradle.ncnn

import app.katari.gradle.emulatorAbis
import app.katari.gradle.extensions.katari
import app.katari.gradle.releasedAbis
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import java.io.File

fun Project.ncnnLibraries() {
    val tools = ncnnBuildTools()
    val provisionFiles = provisionNcnnBuildFiles(tools)
    val androidComponents = extensions.getByType<KotlinMultiplatformAndroidComponentsExtension>()
    val sdkDirectory = androidComponents.sdkComponents.sdkDirectory
    val provisionSdk = provisionNcnnSdkPackages(tools, sdkDirectory)
    val sources = layout.projectDirectory.dir("src/cpp")
    val ncnnSource = layout.file(provider { tools.source.file })
    val minSdk = katari.versions.android.sdk.min.get().toInt()

    val androidLibraries = (releasedAbis + emulatorAbis).map { abi ->
        tasks.register<BuildAndroidNcnnLibraryTask>("buildNcnnLibrary${abi.taskNamePart()}") {
            description = "Compiles the ncnn library for $abi."
            dependsOn(provisionFiles, provisionSdk)
            this.sources.set(sources)
            this.ncnnSource.set(ncnnSource)
            cmakeVersion.set(tools.cmakeVersion)
            this.sdkDirectory.set(sdkDirectory)
            this.abi.set(abi)
            ndkVersion.set(tools.ndkVersion)
            this.minSdk.set(minSdk)
            outputDirectory.set(layout.buildDirectory.dir("ncnn/android/$abi"))
        }
    }
    androidComponents.onVariants { variant ->
        androidLibraries.forEach { library ->
            variant.sources.jniLibs?.addGeneratedSourceDirectory(library, BuildNcnnLibraryTask::outputDirectory)
        }
    }

    val javaHome = providers.systemProperty("java.home")
    val linuxLibrary = tasks.register<BuildLinuxNcnnLibraryTask>("buildNcnnLibraryLinuxX64") {
        description = "Compiles the ncnn library for x86_64 Linux."
        dependsOn(provisionFiles, provisionSdk)
        this.sources.set(sources)
        this.ncnnSource.set(ncnnSource)
        cmakeVersion.set(tools.cmakeVersion)
        this.sdkDirectory.set(sdkDirectory)
        zigArchive.set(layout.file(provider { tools.zig.file }))
        glibcFloor.set(tools.glibcFloor)
        jniHeaders.set(layout.dir(javaHome.map { File(it, "include") }))
        outputDirectory.set(layout.buildDirectory.dir("ncnn/linux-x86-64"))
    }
    extensions.getByType<KotlinMultiplatformExtension>().sourceSets.getByName("desktopMain").resources.srcDir(
        linuxLibrary.flatMap { it.outputDirectory },
    )
}

private fun String.taskNamePart(): String = split('-', '_').joinToString("") {
    it.replaceFirstChar(Char::uppercaseChar)
}
