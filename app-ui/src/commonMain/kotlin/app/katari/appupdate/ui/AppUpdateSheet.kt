package app.katari.appupdate.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.katari.appupdate.AppUpdateStatus
import app.katari.appupdate.check.AvailableUpdate
import app.katari.appupdate.check.ChangeKind
import app.katari.appupdate.check.GithubRelease
import app.katari.appupdate.check.UpdateAsset
import app.katari.appupdate.check.UpdateNotes
import app.katari.appupdate.check.combineReleaseNotes
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.sheet.SheetActions
import app.katari.presentation.kit.surface.PaneDivider
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariPreviewTheme
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.components.MarkdownRender
import org.intellij.markdown.flavours.MarkdownFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The update prompt: what the new version brings, then download and install progress, over whatever screen is open.
 * What the update brings along, such as Android's mpv add-on, goes last in the summary as [broughtAlongSummary] and
 * after the notes as [broughtAlongNotes].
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
            { ReleaseNotes(update.notes, broughtAlongNotes) }
        } else {
            null
        },
        warnings = update.notes.warnings,
    )
}

/**
 * What every release since the installed version changed, one list per kind with its count, then what the update
 * brings along. A long list of fixes shows its first [FIXES_SHOWN] until opened.
 */
@Composable
private fun ReleaseNotes(notes: UpdateNotes, broughtAlong: (@Composable () -> Unit)?) {
    val flavour = remember { GFMFlavourDescriptor() }
    notes.prefaces.forEach { preface -> NotesMarkdown(preface, flavour) }
    notes.kinds.forEach { kind -> ChangeKindNotes(kind, flavour) }
    if (broughtAlong != null) {
        if (notes.hasChanges) PaneDivider()
        broughtAlong()
    }
}

@Composable
private fun ChangeKindNotes(kind: ChangeKind, flavour: MarkdownFlavourDescriptor) {
    val folds = kind.isFixes && kind.changes.size > FIXES_SHOWN
    var open by rememberSaveable(kind.heading) { mutableStateOf(false) }
    val shown = if (folds && !open) kind.changes.take(FIXES_SHOWN) else kind.changes
    Text(
        text = "${kind.heading} · ${kind.changes.size}",
        role = TextRole.GroupLabel,
        tone = ContentTone.Primary,
    )
    NotesMarkdown(shown.joinToString("\n") { "- $it" }, flavour)
    if (folds) {
        Button(
            label = if (open) {
                stringResource(MR.strings.app_update_fewer_fixes)
            } else {
                val hidden = kind.changes.size - FIXES_SHOWN
                pluralStringResource(MR.plurals.app_update_more_fixes, hidden, hidden)
            },
            onClick = { open = !open },
            style = ButtonStyle.Text,
            size = ButtonSize.Small,
        )
    }
}

@Composable
private fun NotesMarkdown(content: String, flavour: MarkdownFlavourDescriptor) {
    MarkdownRender(
        content = content,
        flavour = flavour,
        listBlockSpacing = KatariTheme.spacing.xs,
        listItemSpacing = KatariTheme.spacing.xs,
        listSectionSpacing = KatariTheme.spacing.s,
    )
}

private const val FIXES_SHOWN = 3

@Composable
private fun AppUpdateStatus.detail(): UpdateSheetDetail? = when (this) {
    is AppUpdateStatus.Downloading -> UpdateSheetDetail.Progress(progress)
    AppUpdateStatus.NeedsPermission -> UpdateSheetDetail.Note(stringResource(MR.strings.app_update_permission_note))
    AppUpdateStatus.Installing -> UpdateSheetDetail.Note(stringResource(MR.strings.app_update_installing_note))
    AppUpdateStatus.ReadyToRestart -> UpdateSheetDetail.Note(stringResource(MR.strings.app_update_restart_note))
    is AppUpdateStatus.Failed -> UpdateSheetDetail.Error(error.message())
    else -> null
}

@Composable
private fun Actions(
    status: AppUpdateStatus,
    onUpdate: () -> Unit,
    onCancelDownload: () -> Unit,
    onAllowInstalls: () -> Unit,
    onRestart: () -> Unit,
    onSkipVersion: () -> Unit,
    onOpenReleasePage: () -> Unit,
    onDismiss: () -> Unit,
) {
    val notNow = DialogAction(stringResource(MR.strings.action_not_now), onDismiss)
    when (status) {
        is AppUpdateStatus.Downloading -> SheetActions(
            confirm = null,
            dismiss = DialogAction(stringResource(MR.strings.app_update_cancel_download), onCancelDownload),
        )
        AppUpdateStatus.Installing -> SheetActions(
            confirm = DialogAction(stringResource(MR.strings.app_update_installing), onClick = {}, enabled = false),
        )
        AppUpdateStatus.NeedsPermission -> SheetActions(
            confirm = DialogAction(stringResource(MR.strings.app_update_allow_installs), onAllowInstalls),
            dismiss = notNow,
        )
        AppUpdateStatus.ReadyToRestart -> SheetActions(
            confirm = DialogAction(stringResource(MR.strings.action_restart), onRestart),
            dismiss = notNow,
        )
        is AppUpdateStatus.Failed -> SheetActions(
            confirm = DialogAction(stringResource(MR.strings.action_retry), onUpdate),
            dismiss = notNow,
            neutral = DialogAction(stringResource(MR.strings.update_check_open), onOpenReleasePage),
        )
        else -> SheetActions(
            confirm = DialogAction(stringResource(MR.strings.app_update_now), onUpdate),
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
