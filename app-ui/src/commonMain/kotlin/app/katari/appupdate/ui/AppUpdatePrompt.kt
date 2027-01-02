package app.katari.appupdate.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.katari.appupdate.AppUpdateStatus
import app.katari.appupdate.check.AvailableUpdate
import app.katari.appupdate.check.shownVersion
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.ui.di.LocalAppUiGraph
import app.katari.ui.host.HostEntryPoint
import app.katari.ui.viewer.hasViewerOpen
import cafe.adriel.voyager.navigator.Navigator
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The update prompt over the home, which the automatic checks, the check in Settings and an update that has become
 * ready open, in builds that tell the user of updates. It waits until the user leaves a reader or the player open in
 * [navigator]. [broughtAlong] tells what the platform installs with an update, such as Android's mpv add-on.
 *
 * Where the user installs updates, it leads to the download, and asks to restart once a new version is installed. The
 * user comes back to the app after installing it, which is when this looks.
 */
@HostEntryPoint
@Composable
fun AppUpdatePrompt(navigator: Navigator, broughtAlong: @Composable (AvailableUpdate) -> BroughtAlong? = { null }) {
    val graph = LocalAppUiGraph.current
    val platform = graph.appUpdatePlatform
    val controller = graph.appUpdateController
    if (!platform.checksForUpdates) return
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { controller.lookForReplacement() }
    if (navigator.hasViewerOpen) return
    val state by controller.state.collectAsState()
    if (!state.sheetOpen) return
    val status = state.status
    if (platform.userInstalls && status is AppUpdateStatus.ReadyToRestart) {
        ConfirmDialog(
            title = stringResource(MR.strings.restart_app_title),
            text = stringResource(MR.strings.restart_app_update, shownVersion(status.version)),
            confirmLabel = stringResource(MR.strings.action_restart),
            onConfirm = controller::restart,
            onDismissRequest = controller::closeSheet,
            dismissLabel = stringResource(MR.strings.action_later),
        )
        return
    }
    val update = state.update ?: return
    val context = currentPlatformContext()
    val uriHandler = LocalUriHandler.current
    val extra = broughtAlong(update)
    AppUpdateSheet(
        update = update,
        status = status,
        onUpdate = {
            if (platform.userInstalls) {
                uriHandler.openUri(platform.downloadPage(update))
                controller.closeSheet()
            } else {
                controller.startUpdate()
            }
        },
        leadsToDownload = platform.userInstalls,
        onCancelDownload = controller::cancelDownload,
        onAllowInstalls = { platform.openInstallPermission(context) },
        onRestart = controller::restart,
        onSkipVersion = controller::skipVersion,
        onOpenReleasePage = { uriHandler.openUri(update.pageUrl) },
        onDismiss = controller::closeSheet,
        broughtAlong = extra,
    )
}

/** What an update brings along: [summary] ends the prompt's own, and [notes] follow the release's. */
class BroughtAlong(val summary: String, val notes: @Composable () -> Unit)
