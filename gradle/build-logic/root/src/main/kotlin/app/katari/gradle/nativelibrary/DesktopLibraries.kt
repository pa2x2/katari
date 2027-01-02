package app.katari.gradle.nativelibrary

import app.katari.gradle.desktop.DesktopTarget
import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import java.io.File

/**
 * Registers a task for each [DesktopTarget], named [name] and the target, which compiles the CMake project in `src/cpp`
 * with that target's [sources], and adds the library to the desktop target's resources, where JNA extracts it from.
 * [prerequisites] make [tools] and [sources] ready.
 */
internal fun Project.desktopLibraries(
    name: String,
    tools: NativeBuildTools,
    sources: (DesktopTarget) -> List<SourceArchive>,
    sdkDirectory: Provider<Directory>,
    prerequisites: List<Any>,
    configure: BuildDesktopLibraryTask.() -> Unit,
) {
    val resources = extensions.getByType<KotlinMultiplatformExtension>().sourceSets.getByName("desktopMain").resources
    DesktopTarget.entries.forEach { target ->
        val library = tasks.register<BuildDesktopLibraryTask>("$name${target.taskSuffix}") {
            dependsOn(prerequisites)
            this.target.set(target)
            this.sources.set(layout.projectDirectory.dir("src/cpp"))
            sourceArchives.set(sources(target))
            cmakeVersion.set(tools.cmakeVersion)
            this.sdkDirectory.set(sdkDirectory)
            zigArchive.set(tools.zig.file)
            glibcFloor.set(tools.glibcFloor)
            outputDirectory.set(layout.buildDirectory.dir("nativeLibrary/${target.jnaFolder}"))
            configure()
        }
        resources.srcDir(library.flatMap { it.outputDirectory })
    }
}

/** The include folder of the JDK running Gradle, for [BuildDesktopLibraryTask.jniHeaders]. */
internal fun Project.jdkJniHeaders(): Provider<Directory> =
    layout.dir(providers.systemProperty("java.home").map { File(it, "include") })
