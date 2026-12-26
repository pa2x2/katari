package app.katari.gradle.nativelibrary

import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import java.io.File

/**
 * Registers the task [name], which compiles the CMake project in `src/cpp` with [sources] for x86_64 Linux, and adds the
 * library to the desktop target's resources, where JNA extracts it from. [prerequisites] make [tools] and [sources]
 * ready.
 */
internal fun Project.linuxLibrary(
    name: String,
    tools: NativeBuildTools,
    sources: List<SourceArchive>,
    sdkDirectory: Provider<Directory>,
    prerequisites: List<Any>,
    configure: BuildLinuxLibraryTask.() -> Unit,
) {
    val library = tasks.register<BuildLinuxLibraryTask>(name) {
        dependsOn(prerequisites)
        this.sources.set(layout.projectDirectory.dir("src/cpp"))
        sourceArchives.set(sources)
        cmakeVersion.set(tools.cmakeVersion)
        this.sdkDirectory.set(sdkDirectory)
        zigArchive.set(tools.zig.file)
        glibcFloor.set(tools.glibcFloor)
        outputDirectory.set(layout.buildDirectory.dir("nativeLibrary/linux-x86-64"))
        configure()
    }
    extensions.getByType<KotlinMultiplatformExtension>().sourceSets.getByName("desktopMain").resources.srcDir(
        library.flatMap { it.outputDirectory },
    )
}

/** The include folder of the JDK running Gradle, for [BuildLinuxLibraryTask.jniHeaders]. */
internal fun Project.jdkJniHeaders(): Provider<Directory> =
    layout.dir(providers.systemProperty("java.home").map { File(it, "include") })
