package app.katari.desktop.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.appupdate.AppUpdateController
import app.katari.appupdate.ui.AppUpdateSheet
import app.katari.desktop.application.installation.AppInstallation
import app.katari.desktop.viewer.hasViewerOpen
import cafe.adriel.voyager.navigator.Navigator

/**
 * Hosts the update prompt over the home, which the automatic checks, the check in Settings and an update that has
 * become ready open. It waits until the user leaves a reader or the player open in [navigator], as Android's does,
 * which its own activity hosts. Only an [installation] that updates itself shows it.
 */
@Composable
fun DesktopAppUpdatePrompt(installation: AppInstallation, controller: AppUpdateController, navigator: Navigator) {
    if (installation.update == null || navigator.hasViewerOpen) return
    val state by controller.state.collectAsState()
    val update = state.update
    if (!state.sheetOpen || update == null) return
    val uriHandler = LocalUriHandler.current
    AppUpdateSheet(
        update = update,
        status = state.status,
        onUpdate = controller::startUpdate,
        onCancelDownload = controller::cancelDownload,
        // Desktop installs need no permission
        onAllowInstalls = {},
        onRestart = controller::restart,
        onSkipVersion = controller::skipVersion,
        onOpenReleasePage = { uriHandler.openUri(update.pageUrl) },
        onDismiss = controller::closeSheet,
    )
}
