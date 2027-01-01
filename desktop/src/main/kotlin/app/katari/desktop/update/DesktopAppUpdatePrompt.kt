package app.katari.desktop.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.katari.appupdate.AppUpdateController
import app.katari.appupdate.AppUpdateStatus
import app.katari.appupdate.check.shownVersion
import app.katari.appupdate.ui.AppUpdateSheet
import app.katari.desktop.application.installation.AppInstallation
import app.katari.desktop.application.installation.SelfUpdate
import app.katari.desktop.application.installation.SystemPackageUpdate
import app.katari.desktop.viewer.hasViewerOpen
import app.katari.presentation.kit.dialog.ConfirmDialog
import cafe.adriel.voyager.navigator.Navigator
import tachiyomi.core.common.Constants
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Hosts the update prompt over the home, which the automatic checks, the check in Settings and an update that has
 * become ready open. It waits until the user leaves a reader or the player open in [navigator], as Android's does,
 * which its own activity hosts. Only an [installation] the app looks for updates of shows it.
 *
 * Where the user installs the release's package, the prompt leads to its download, and the app asks to restart once it
 * finds a new version installed. The user comes back to the window after installing it, which is when this looks.
 */
@Composable
fun DesktopAppUpdatePrompt(installation: AppInstallation, controller: AppUpdateController, navigator: Navigator) {
    val installed = installation.update ?: return
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { controller.lookForReplacement() }
    if (navigator.hasViewerOpen) return
    val state by controller.state.collectAsState()
    val status = state.status
    if (installed is SystemPackageUpdate && status is AppUpdateStatus.ReadyToRestart) {
        if (state.sheetOpen) {
            ConfirmDialog(
                title = stringResource(MR.strings.restart_app_title),
                text = stringResource(MR.strings.restart_app_update, shownVersion(status.version)),
                confirmLabel = stringResource(MR.strings.action_restart),
                onConfirm = controller::restart,
                onDismissRequest = controller::closeSheet,
                dismissLabel = stringResource(MR.strings.action_later),
            )
        }
        return
    }
    val update = state.update
    if (!state.sheetOpen || update == null) return
    val uriHandler = LocalUriHandler.current
    AppUpdateSheet(
        update = update,
        status = status,
        onUpdate = when (installed) {
            is SelfUpdate -> controller::startUpdate
            is SystemPackageUpdate -> {
                {
                    // The website offers only the newest stable version
                    uriHandler.openUri(if (update.prerelease) update.pageUrl else Constants.URL_DOWNLOAD_LINUX)
                    controller.closeSheet()
                }
            }
        },
        leadsToDownload = installed is SystemPackageUpdate,
        onCancelDownload = controller::cancelDownload,
        // Desktop installs need no permission
        onAllowInstalls = {},
        onRestart = controller::restart,
        onSkipVersion = controller::skipVersion,
        onOpenReleasePage = { uriHandler.openUri(update.pageUrl) },
        onDismiss = controller::closeSheet,
    )
}
