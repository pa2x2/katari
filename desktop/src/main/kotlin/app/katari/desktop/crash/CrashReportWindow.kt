package app.katari.desktop.crash

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.window.ApplicationScope
import app.katari.desktop.application.DesktopAppVariant
import app.katari.desktop.di.DesktopGraph
import app.katari.desktop.window.AppWindowFrame
import app.katari.desktop.window.rememberOpeningWindowState
import app.katari.ui.host.CrashUiRoot
import eu.kanade.presentation.crash.CrashScreen
import eu.kanade.tachiyomi.crash.UncaughtCrashHandling
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/**
 * The window in crash-report mode: only the crash screen for the exception in [report], which offers the logs and a
 * restart into a normal start. It opens where the app's window was but doesn't save where it goes: a normal start may
 * already run beside it, and saving writes the whole settings file as this process read it.
 */
@Composable
fun ApplicationScope.CrashReportWindow(graph: DesktopGraph, report: Path) {
    AppWindowFrame(
        graph = graph,
        state = rememberOpeningWindowState(graph.windowPreferences),
        title = DesktopAppVariant.current.displayName,
        onCloseWindow = ::exitApplication,
        onQuit = ::exitApplication,
        uiRoot = { CrashUiRoot(graph, it) },
    ) {
        val exception = remember(report) { UncaughtCrashHandling.decode(readReport(report)) }
        CrashScreen(exception = exception, onRestartClick = graph.appRestart::request)
    }
}

private fun readReport(report: Path): String? = try {
    Files.readString(report)
} catch (_: IOException) {
    null
}
