package app.katari.appupdate.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import app.katari.appupdate.check.AvailableUpdate
import app.katari.appupdate.mpvaddon.restartKatari
import app.katari.appupdate.mpvaddon.ui.MpvAddonBroughtAlongNotes
import app.katari.appupdate.mpvaddon.ui.MpvAddonRestartDialog
import app.katari.appupdate.mpvaddon.ui.MpvAddonUpdateSheet
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.shortFileSize
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The prompts for the mpv add-on's own updates, which the automatic checks and the checks in Settings open. Katari's
 * update comes first: these wait for its prompt, and don't show when it brings the add-on along. Builds that can't
 * update themselves still keep the add-on current.
 */
@Composable
internal fun MpvAddonPrompts(services: AppUpdateServices) {
    val appState by services.controller.state.collectAsState()
    val appUpdate = appState.update
    val katariFirst = services.platform.checksForUpdates && appState.sheetOpen && appUpdate != null
    if (katariFirst || appUpdate?.let(services.platform::addonOf) != null) return

    val context = LocalContext.current
    val controller = services.mpvAddonController
    val prompt by controller.prompt.collectAsState()
    val install by controller.state.collectAsState()
    val update = prompt.update
    if (prompt.sheetOpen && update != null) {
        MpvAddonUpdateSheet(
            update = update,
            status = install.status,
            onUpdate = controller::install,
            onCancelDownload = controller::cancel,
            onAllowInstalls = { controller.openInstallPermission(context) },
            onSkipVersion = controller::skipVersion,
            onDismiss = controller::closeSheet,
        )
    }
    if (prompt.restartOpen) {
        MpvAddonRestartDialog(
            onRestart = { restartKatari(context) },
            onDismiss = controller::closeRestartPrompt,
        )
    }
}

/** The mpv add-on [update] installs along with Katari, for its prompt. */
@Composable
internal fun AppUpdateServices.mpvAddonWith(update: AvailableUpdate): BroughtAlong? = platform.addonOf(update)?.let {
    BroughtAlong(
        summary = stringResource(MR.strings.mpv_addon_download_size, shortFileSize(it.apk.size)),
        notes = { MpvAddonBroughtAlongNotes(it) },
    )
}
