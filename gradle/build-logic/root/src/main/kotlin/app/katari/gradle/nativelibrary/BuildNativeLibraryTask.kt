package app.katari.gradle.nativelibrary

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ArchiveOperations
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

/** Builds the CMake project in [sources] and takes the shared libraries it leaves at the top of its build folder. */
abstract class BuildNativeLibraryTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: DirectoryProperty

    @get:Nested
    abstract val sourceArchives: ListProperty<SourceArchive>

    @get:Input
    abstract val cmakeVersion: Property<String>

    @get:Internal
    abstract val sdkDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @get:Inject
    abstract val fileSystemOperations: FileSystemOperations

    @get:Inject
    abstract val archiveOperations: ArchiveOperations

    /** The folder in [outputDirectory] the libraries go in, in the layout their consumer loads them from. */
    protected abstract fun libraryFolder(): String

    /** Which files the build leaves are the libraries, as a pattern. */
    protected open fun libraryFiles(): String = "*.so"

    protected abstract fun toolchainArguments(work: File): List<String>

    protected open fun environment(work: File): Map<String, String> = emptyMap()

    @TaskAction
    fun build() {
        val work = temporaryDir.apply {
            deleteRecursively()
            mkdirs()
        }
        val sourceArguments = sourceArchives.get().map { archive ->
            val folder = unpack(archive.file, work.resolve("sources/${archive.cmakeVariable}"))
            "-D${archive.cmakeVariable}=${folder.absolutePath}"
        }
        val cmake = sdkDirectory.get().asFile.resolve("cmake/${cmakeVersion.get()}/bin")
        val build = work.resolve("build")
        val log = work.resolve("build.log")
        val environment = environment(work)
        run(
            log,
            environment,
            listOf(
                cmake.resolve("cmake").absolutePath,
                "-S",
                sources.get().asFile.absolutePath,
                "-B",
                build.absolutePath,
                "-G",
                "Ninja",
                "-DCMAKE_MAKE_PROGRAM=${cmake.resolve("ninja").absolutePath}",
                "-DCMAKE_BUILD_TYPE=Release",
            ) + sourceArguments + toolchainArguments(work),
        )
        run(log, environment, listOf(cmake.resolve("cmake").absolutePath, "--build", build.absolutePath))
        fileSystemOperations.sync {
            from(build) {
                include(libraryFiles())
                into(libraryFolder())
            }
            into(outputDirectory)
        }
        work.listFiles()?.filter { it != log }?.forEach(File::deleteRecursively)
    }

    /**
     * Unpacks [archive] into [target] and returns the folder of its files, which most archives wrap in one of theirs.
     */
    protected fun unpack(archive: File, target: File): File {
        target.mkdirs()
        if (archive.extension == "zip") {
            fileSystemOperations.copy {
                from(archiveOperations.zipTree(archive))
                into(target)
            }
        } else {
            // Gradle's tarTree can't read xz.
            execOperations.exec { commandLine("tar", "-xf", archive.absolutePath, "-C", target.absolutePath) }
        }
        return target.listFiles()?.singleOrNull()?.takeIf(File::isDirectory) ?: target
    }

    private fun run(log: File, environment: Map<String, String>, command: List<String>) {
        val result = FileOutputStream(log, true).use { output ->
            execOperations.exec {
                commandLine(command)
                environment(environment)
                standardOutput = output
                errorOutput = output
                isIgnoreExitValue = true
            }
        }
        if (result.exitValue != 0) {
            throw GradleException("${File(command.first()).name} failed for ${outputDirectory.get()}; see $log")
        }
    }
}
