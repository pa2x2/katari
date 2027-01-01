package app.katari.appupdate.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.katari.appupdate.AppUpdateStatus
import app.katari.appupdate.check.AvailableUpdate
import app.katari.appupdate.check.GithubRelease
import app.katari.appupdate.check.UpdateAsset
import app.katari.appupdate.check.combineReleaseNotes
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.sheet.SheetActions
import app.katari.presentation.kit.theme.KatariPreviewTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The update prompt: what the new version brings, then download and install progress, over whatever screen is open.
 * What the update brings along, such as Android's mpv add-on, goes last in the summary as [broughtAlongSummary] and
 * after the notes as [broughtAlongNotes]. Where the user installs the update, [onUpdate] [leadsToDownload].
 */
@Composable
fun AppUpdateSheet(
    update: AvailableUpdate,
    status: AppUpdateStatus,
    onUpdate: () -> Unit,
    onCancelDownload: () -> Unit,
    onAllowInstalls: () -> Unit,
    onRestart: () -> Unit,
    onSkipVersion: () -> Unit,
    onOpenReleasePage: () -> Unit,
    onDismiss: () -> Unit,
    leadsToDownload: Boolean = false,
    broughtAlongSummary: String? = null,
    broughtAlongNotes: (@Composable () -> Unit)? = null,
) {
    UpdateSheetFrame(
        title = stringResource(MR.strings.app_update_available),
        summary = update.summary(broughtAlongSummary),
        detail = status.detail(),
        onOpenReleasePage = onOpenReleasePage,
        onDismiss = onDismiss,
        actions = {
            Actions(
                status = status,
                leadsToDownload = leadsToDownload,
                onUpdate = onUpdate,
                onCancelDownload = onCancelDownload,
                onAllowInstalls = onAllowInstalls,
                onRestart = onRestart,
                onSkipVersion = onSkipVersion,
                onOpenReleasePage = onOpenReleasePage,
                onDismiss = onDismiss,
            )
        },
        notes = if (update.notes.hasChanges || broughtAlongNotes != null) {
            {
                ReleaseNotes(update.notes)
                broughtAlongNotes?.invoke()
            }
        } else {
            null
        },
        warnings = update.notes.warnings,
    )
}

@Composable
private fun AppUpdateStatus.detail(): UpdateSheetDetail? = when (this) {
    is AppUpdateStatus.Downloading -> UpdateSheetDetail.Progress(progress, downloadingText(progress))
    AppUpdateStatus.NeedsPermission -> UpdateSheetDetail.Note(stringResource(MR.strings.app_update_permission_note))
    AppUpdateStatus.Installing -> UpdateSheetDetail.Note(stringResource(MR.strings.app_update_installing_note))
    is AppUpdateStatus.Preparing -> UpdateSheetDetail.Progress(
        fraction = progress,
        text = preparingText(progress),
        note = stringResource(MR.strings.app_update_preparing_note),
    )
    is AppUpdateStatus.Failed -> UpdateSheetDetail.Error(error.message())
    else -> null
}

@Composable
private fun Actions(
    status: AppUpdateStatus,
    leadsToDownload: Boolean,
    onUpdate: () -> Unit,
    onCancelDownload: () -> Unit,
    onAllowInstalls: () -> Unit,
    onRestart: () -> Unit,
    onSkipVersion: () -> Unit,
    onOpenReleasePage: () -> Unit,
    onDismiss: () -> Unit,
) {
    val download = stringResource(MR.strings.action_download).takeIf { leadsToDownload }
    val notNow = DialogAction(stringResource(MR.strings.action_not_now), onDismiss)
    when (status) {
        is AppUpdateStatus.Downloading -> SheetActions(
            confirm = null,
            dismiss = DialogAction(stringResource(MR.strings.action_cancel_download), onCancelDownload),
        )
        AppUpdateStatus.Installing -> SheetActions(
            confirm = DialogAction(stringResource(MR.strings.app_update_installing), onClick = {}, enabled = false),
        )
        is AppUpdateStatus.Preparing -> SheetActions(
            confirm = DialogAction(stringResource(MR.strings.action_restart), onClick = {}, enabled = false),
        )
        AppUpdateStatus.NeedsPermission -> SheetActions(
            confirm = DialogAction(stringResource(MR.strings.app_update_allow_installs), onAllowInstalls),
            dismiss = notNow,
        )
        is AppUpdateStatus.ReadyToRestart -> SheetActions(
            confirm = DialogAction(stringResource(MR.strings.action_restart), onRestart),
            dismiss = notNow,
        )
        is AppUpdateStatus.Failed -> SheetActions(
            confirm = DialogAction(download ?: stringResource(MR.strings.action_retry), onUpdate),
            dismiss = notNow,
            neutral = DialogAction(stringResource(MR.strings.update_check_open), onOpenReleasePage),
        )
        else -> SheetActions(
            confirm = DialogAction(download ?: stringResource(MR.strings.app_update_now), onUpdate),
            dismiss = notNow,
            neutral = DialogAction(stringResource(MR.strings.app_update_skip_version), onSkipVersion)
                .takeIf { status == AppUpdateStatus.Available },
        )
    }
}

@PreviewLightDark
@Composable
private fun AppUpdateSheetPreview() {
    KatariPreviewTheme {
        AppUpdateSheet(
            update = AvailableUpdate(
                release = GithubRelease(tagName = "v1.13.0", pageUrl = ""),
                version = "1.13.0",
                prerelease = false,
                asset = UpdateAsset(name = "katari-v1.13.0.apk", url = "", size = 64_620_723, sha256 = null),
                notes = combineReleaseNotes(
                    listOf(
                        "### Highlights\n\n- **App:** Updates say what they bring.\n\n" +
                            "### Added\n\n- **App:** The update prompt is a sheet.",
                        "### Fixed\n\n" +
                            "- **Library:** Covers keep their size.\n" +
                            "- **Sync:** Signing in no longer fails.\n" +
                            "- **Library:** Badges no longer cover the unread count.\n" +
                            "- **App:** Starting no longer crashes.",
                    ),
                ),
            ),
            status = AppUpdateStatus.Downloading(0.42f),
            onUpdate = {},
            onCancelDownload = {},
            onAllowInstalls = {},
            onRestart = {},
            onSkipVersion = {},
            onOpenReleasePage = {},
            onDismiss = {},
        )
    }
}
