package app.katari.gradle.nativelibrary

import app.katari.gradle.emulatorAbis
import app.katari.gradle.extensions.katari
import app.katari.gradle.releasedAbis
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register

/**
 * Registers a task for each ABI the apps are built for, named [name] and the ABI, which compiles the CMake project in
 * `src/cpp` with that ABI's [sources], and packs the libraries with the Android target. [prerequisites] make [tools]
 * and [sources] ready.
 */
internal fun Project.androidLibraries(
    name: String,
    tools: NativeBuildTools,
    sources: (abi: String) -> List<SourceArchive>,
    prerequisites: List<Any>,
    configure: BuildAndroidLibraryTask.() -> Unit,
) {
    val androidComponents = extensions.getByType<KotlinMultiplatformAndroidComponentsExtension>()
    val minSdk = katari.versions.android.sdk.min.get().toInt()
    val libraries = (releasedAbis + emulatorAbis).map { abi ->
        tasks.register<BuildAndroidLibraryTask>("$name${abi.taskNamePart()}") {
            dependsOn(prerequisites)
            this.sources.set(layout.projectDirectory.dir("src/cpp"))
            sourceArchives.set(sources(abi))
            cmakeVersion.set(tools.cmakeVersion)
            sdkDirectory.set(androidComponents.sdkComponents.sdkDirectory)
            this.abi.set(abi)
            ndkVersion.set(tools.ndkVersion)
            this.minSdk.set(minSdk)
            outputDirectory.set(layout.buildDirectory.dir("nativeLibrary/android/$abi"))
            configure()
        }
    }
    androidComponents.onVariants { variant ->
        libraries.forEach { library ->
            variant.sources.jniLibs?.addGeneratedSourceDirectory(library, BuildNativeLibraryTask::outputDirectory)
        }
    }
}

private fun String.taskNamePart(): String = split('-', '_').joinToString("") {
    it.replaceFirstChar(Char::uppercaseChar)
}
