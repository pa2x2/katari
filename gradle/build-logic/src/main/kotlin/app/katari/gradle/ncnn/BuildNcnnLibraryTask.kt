package app.katari.gradle.ncnn

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ArchiveOperations
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

@CacheableTask
abstract class BuildNcnnLibraryTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val ncnnSource: RegularFileProperty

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

    /** The folder in [outputDirectory] the library goes in, in the layout its consumer loads it from. */
    protected abstract fun libraryFolder(): String

    protected abstract fun toolchainArguments(work: File): List<String>

    protected open fun environment(work: File): Map<String, String> = emptyMap()

    @TaskAction
    fun build() {
        val work = temporaryDir.apply {
            deleteRecursively()
            mkdirs()
        }
        val ncnn = work.resolve("ncnn")
        fileSystemOperations.copy {
            from(archiveOperations.zipTree(ncnnSource))
            into(ncnn)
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
                "-DNCNN_SOURCE_DIR=${ncnn.absolutePath}",
            ) + toolchainArguments(work),
        )
        run(log, environment, listOf(cmake.resolve("cmake").absolutePath, "--build", build.absolutePath))
        fileSystemOperations.sync {
            from(build.resolve(LIBRARY)) { into(libraryFolder()) }
            into(outputDirectory)
        }
        work.listFiles()?.filter { it != log }?.forEach(File::deleteRecursively)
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

    internal companion object {
        const val LIBRARY = "libkatari_ncnn.so"
    }
}
