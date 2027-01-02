package app.katari.desktop.application.classdata

import app.katari.desktop.application.LauncherContract
import app.katari.desktop.application.classdata.ArchiveBuild.runWithinApp
import app.katari.desktop.system.DesktopSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.IOException
import kotlin.io.path.Path
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.minutes

/**
 * Builds a version's class data archive before the version first starts, from the classes the version before it
 * recorded: without it every screen's first opening after an update loads and links its classes on the window thread.
 * The archive holds the new version's own classes, so the new version builds it, started by the running one with
 * [LauncherContract.BUILD_CLASS_DATA_ARGUMENT]. A build that fails or takes too long costs only the archive: the new
 * version then builds one as it runs ([ClassDataArchive]).
 */
internal object FirstArchiveBuild {
    /** Has the version [launch] starts build its archive, and returns once it has or gave up. */
    suspend fun runIn(launch: List<String>, onProgress: (Float) -> Unit) {
        val built = withTimeoutOrNull(TIME_LIMIT) {
            runInterruptible(Dispatchers.IO) {
                try {
                    val exitCode = ProcessBuilder(launch + LauncherContract.BUILD_CLASS_DATA_ARGUMENT)
                        .redirectError(ProcessBuilder.Redirect.DISCARD)
                        .runWithinApp { line ->
                            if (line.startsWith(PROGRESS)) {
                                line.removePrefix(PROGRESS).toIntOrNull()?.let { onProgress(it / 100f) }
                            }
                        }
                    exitCode == 0
                } catch (e: IOException) {
                    logcat(LogPriority.WARN, e) { "Can't start the new version to build its class data archive" }
                    false
                }
            }
        }
        if (built != true) logcat(LogPriority.WARN) { "The new version starts without a class data archive" }
    }

    fun isRequestedIn(arguments: Array<String>): Boolean = LauncherContract.BUILD_CLASS_DATA_ARGUMENT in arguments

    /** This process's part, as the version whose archive is built. */
    fun run(system: DesktopSystem): Nothing {
        val folder = System.getProperty(LauncherContract.CLASS_DATA_PROPERTY)?.let { ClassDataFolder(Path(it)) }
        val built = folder != null && runBlocking {
            folder.takeOverPreviousBuild(::isOnClassPath)
            var reported = -1
            ArchiveBuild.run(system, folder, folder.collectSessions(::isRunning)) { progress ->
                val percent = (progress * 100).toInt()
                // A second build starts over, and the bar stands still until it is as far as the first
                if (percent > reported) {
                    reported = percent
                    println("$PROGRESS$percent")
                }
            } == true
        }
        exitProcess(if (built) 0 else 1)
    }

    // The version before this one reads it, so a later version must still print it so, followed by whole percents
    private const val PROGRESS = "class data archive: "

    // Several times what a build takes on a fast computer; the update waits for it
    private val TIME_LIMIT = 1.minutes
}
