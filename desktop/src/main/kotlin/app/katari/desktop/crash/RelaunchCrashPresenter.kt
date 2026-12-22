package app.katari.desktop.crash

import app.katari.desktop.application.AppRelaunch
import app.katari.desktop.storage.DesktopDirectories
import eu.kanade.tachiyomi.crash.CrashPresenter
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/**
 * Writes the report to the state directory and starts the app again in crash-report mode, whose window shows only the
 * crash screen; a window that crashed may not draw again. Then it ends this process, since nothing else on desktop
 * ends it after an uncaught exception.
 *
 * Only the first crash is presented: one failure, such as a database that can't be opened, often goes uncaught on
 * several threads before the process ends, and each would open a crash screen of its own.
 */
class RelaunchCrashPresenter(
    private val directories: DesktopDirectories,
    private val relaunch: AppRelaunch,
) : CrashPresenter {
    private val presented = AtomicBoolean(false)

    override fun present(report: String) {
        if (presented.getAndSet(true)) return
        try {
            val file = directories.state.resolve(REPORT_FILE_NAME)
            Files.writeString(file, report)
            relaunch.start(crashReport = file)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Can't open the crash screen" }
        } finally {
            exitProcess(EXIT_STATUS)
        }
    }

    private companion object {
        const val REPORT_FILE_NAME = "crash-report.txt"

        const val EXIT_STATUS = 1
    }
}
