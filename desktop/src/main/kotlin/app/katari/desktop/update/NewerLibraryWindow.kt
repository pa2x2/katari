package app.katari.desktop.update

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.window.ApplicationScope
import app.katari.desktop.application.DesktopAppVariant
import app.katari.desktop.application.DesktopBuildInfo
import app.katari.desktop.di.DesktopGraph
import app.katari.desktop.window.AppWindowFrame
import app.katari.desktop.window.rememberOpeningWindowState
import app.katari.presentation.kit.feedback.InfoScreen
import app.katari.presentation.kit.feedback.PageArt
import app.katari.presentation.kit.mascot.PonPose
import app.katari.ui.host.CrashUiRoot
import tachiyomi.core.common.Constants
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The only window when a newer version of the app has changed the library: it says so and leads to the download. Like
 * the crash screen's window, it may stand beside a running app, so it saves nothing.
 */
@Composable
fun ApplicationScope.NewerLibraryWindow(graph: DesktopGraph) {
    AppWindowFrame(
        graph = graph,
        state = rememberOpeningWindowState(graph.windowPreferences),
        title = DesktopAppVariant.current.displayName,
        onCloseWindow = ::exitApplication,
        onQuit = ::exitApplication,
        uiRoot = { CrashUiRoot(graph, it) },
    ) {
        val uriHandler = LocalUriHandler.current
        InfoScreen(
            art = PageArt.Mascot(PonPose.Read),
            headingText = stringResource(MR.strings.newer_library_title),
            subtitleText = stringResource(MR.strings.newer_library_description, DesktopBuildInfo.VERSION_NAME),
            acceptText = stringResource(MR.strings.action_download),
            onAcceptClick = { uriHandler.openUri(Constants.URL_DOWNLOAD_LINUX) },
            rejectText = stringResource(MR.strings.action_quit),
            onRejectClick = ::exitApplication,
        ) {}
    }
}
