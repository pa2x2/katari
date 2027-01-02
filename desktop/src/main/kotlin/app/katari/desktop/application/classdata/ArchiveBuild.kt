package app.katari.desktop.application.classdata

import app.katari.desktop.application.thisJavaCommand
import app.katari.desktop.system.DesktopSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.IOException
import java.nio.file.Path
import kotlin.concurrent.thread
import kotlin.io.path.deleteIfExists
import kotlin.io.path.readText

/**
 * Builds class data archives in a process of their own: the JVM the app runs on, with the options the app was started
 * with, so the archive matches the runs that map it. The JVM builds an archive only as a process of its own, and one
 * that adds this process's classes would stop all of its threads while it writes, the window's too.
 *
 * A build ends with the app: it runs from the AppImage, whose mount ends with the app, and would crash once it read
 * from it. Where the system can, it ends the build with the app however the app ends
 * ([DesktopSystem.backgroundCommand]); elsewhere a shutdown hook kills it as the app's JVM exits in order. It is killed
 * rather than asked to end, as the JVM leaves a request to end until it has written the archive.
 */
internal object ArchiveBuild {

    /**
     * Builds [folder]'s archive from [collection], what it has collected, and tells whether it was built whole, or null
     * where the app wasn't started by a Java command it can rerun. Where the JVM can't build it, it is built again from
     * less, as the collection may hold more than an archive can ([ClassDataFolder]): that build working is what tells,
     * since the JVM ends in the same way when the disk is full, say. [onProgress] gets how far a build has come, 0–1,
     * and starts over with the second. Cancelling it kills the build.
     */
    suspend fun run(
        system: DesktopSystem,
        folder: ClassDataFolder,
        collection: ClassList,
        onProgress: ((Float) -> Unit)? = null,
    ): Boolean? {
        val exitCode = build(system, folder, folder.collected, collection, onProgress) ?: return null
        if (exitCode == 0) {
            folder.keepBuilt(collection)
            return true
        }
        // Killed rather than given up by the JVM: by the system for its memory, or as the app exits
        if (exitCode != JVM_GAVE_UP) return false
        val reduced = folder.reduce(collection) ?: return false
        if (build(system, folder, folder.reduced, reduced, onProgress) != 0) {
            folder.reduced.deleteIfExists()
            return false
        }
        folder.keepBuiltReduced(reduced)
        logcat { "The class data archive can't hold all that was collected; it takes no more lambdas" }
        return true
    }

    /** Builds [folder]'s archive from the list [classes] in [classList], and returns the build's exit code. */
    private suspend fun build(
        system: DesktopSystem,
        folder: ClassDataFolder,
        classList: Path,
        classes: ClassList,
        onProgress: ((Float) -> Unit)?,
    ): Int? = runInterruptible(Dispatchers.IO) {
        val progress = onProgress?.let { ArchiveBuildProgress(classes, it) }
        val logging = listOfNotNull(progress?.let { ArchiveBuildProgress.LOG_OPTION }, ERROR_LOG_OPTION)
        val command = command(system, classList, folder.building, logging) ?: return@runInterruptible null
        val exitCode = ProcessBuilder(command)
            .apply {
                // The options it held are among the app's own, which the command passes already
                environment().remove("JDK_JAVA_OPTIONS")
            }
            .redirectError(folder.buildErrors.toFile())
            .runWithinApp(progress?.let { it::onLogLine })
        if (exitCode != 0) {
            folder.building.deleteIfExists()
            logcat(LogPriority.WARN) {
                "The class data archive's build ended with $exitCode: ${folder.buildErrors.readText().trim()}"
            }
        }
        folder.buildErrors.deleteIfExists()
        exitCode
    }

    /**
     * Starts this build process, waits for it and returns its exit code. [onOutputLine] gets what it prints, on a
     * thread of its own. The process is killed when the wait is interrupted and when the app exits.
     */
    fun ProcessBuilder.runWithinApp(onOutputLine: ((String) -> Unit)?): Int {
        if (onOutputLine == null) redirectOutput(ProcessBuilder.Redirect.DISCARD)
        val process = start()
        // A read can't be interrupted as the wait for the process can
        onOutputLine?.let { onLine ->
            val _ =
                thread(name = "Class data archive build output", isDaemon = true) { process.forEachOutputLine(onLine) }
        }
        return process.waitWithinApp()
    }

    private fun Process.forEachOutputLine(onLine: (String) -> Unit) {
        try {
            inputReader().forEachLine(onLine)
        } catch (_: IOException) {
            // Killed while it printed
        }
    }

    private fun Process.waitWithinApp(): Int {
        val stopOnExit = Thread({ destroyForcibly() }, "Class data archive build stop")
        try {
            Runtime.getRuntime().addShutdownHook(stopOnExit)
        } catch (_: IllegalStateException) {
            // The app began exiting as the build started
            return destroyForcibly().waitFor()
        }
        return try {
            waitFor()
        } finally {
            destroyForcibly()
            try {
                Runtime.getRuntime().removeShutdownHook(stopOnExit)
            } catch (_: IllegalStateException) {
                // The app is exiting, past removing hooks; the build is killed already
            }
        }
    }

    private fun command(
        system: DesktopSystem,
        classList: Path,
        archive: Path,
        logging: List<String>,
    ): List<String>? {
        val java = thisJavaCommand() ?: return null
        // The app's run records its classes and maps the archive there is; the build does neither
        val options = java.drop(1).filterNot { option -> RUN_ONLY_OPTIONS.any(option::startsWith) }
        val build = listOf(java.first()) + options + logging + listOf(
            "-Xshare:dump",
            "-XX:SharedClassListFile=$classList",
            "-XX:SharedArchiveFile=$archive",
            // Archives the classes linked to each other as well, which a run would otherwise do on the window thread
            // as a screen first uses them: a good part of the stutter of a screen's first opening. With it the JVM
            // archives lambdas only from the class list's resolved entries, not from its lambda lines (ClassList)
            "-XX:+AOTClassLinking",
            "-cp",
            System.getProperty("java.class.path"),
        )
        // So the app's own work, and the user's, comes first
        return system.backgroundCommand(build)
    }

    // What the JVM exits with when it can't build the archive, whatever the reason
    private const val JVM_GAVE_UP = 1

    // Apart from what else it prints, for the app's own log
    private const val ERROR_LOG_OPTION = "-Xlog:all=error:stderr:none"

    private val RUN_ONLY_OPTIONS = listOf("-XX:DumpLoadedClassList=", "-XX:SharedArchiveFile=")
}
