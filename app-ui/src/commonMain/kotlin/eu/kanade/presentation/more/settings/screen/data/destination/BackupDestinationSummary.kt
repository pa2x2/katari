package eu.kanade.presentation.more.settings.screen.data.destination

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import app.katari.presentation.kit.theme.ContentTone
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** How a destination's backups stand, as its row says it; [isProblem] for one the person should look into. */
@Immutable
data class BackupDestinationSummary(val text: String, val tone: ContentTone, val isProblem: Boolean)

@Composable
fun backupDestinationSummary(state: BackupDestinationState): BackupDestinationSummary {
    val place = state.place
    return when {
        place is BackupDestinationPlace.NeedsSetup -> BackupDestinationSummary(
            stringResource(place.reason),
            if (place.isProblem) ContentTone.Error else ContentTone.Inherit,
            isProblem = place.isProblem,
        )
        state.lastFailure.isNotEmpty() -> BackupDestinationSummary(
            stringResource(MR.strings.backup_last_failed, state.lastFailure),
            ContentTone.Error,
            isProblem = true,
        )
        state.waitingSince > 0 -> BackupDestinationSummary(
            stringResource(MR.strings.backup_waiting_since, relativeTimeSpanString(state.waitingSince)),
            ContentTone.Warning,
            isProblem = false,
        )
        else -> BackupDestinationSummary(lastBackupText(state), ContentTone.Inherit, isProblem = false)
    }
}

/** When the destination last took a backup, or that one is under way, and how many of this device's it keeps. */
@Composable
fun lastBackupText(state: BackupDestinationState): String = listOf(
    backupHeadline(state),
    pluralStringResource(MR.plurals.backup_kept, state.kept, state.kept).takeIf { state.lastBackupAt > 0 },
).filterNotNull().joinToLine()

@Composable
fun backupHeadline(state: BackupDestinationState): String = when {
    state.isBackingUp -> stringResource(MR.strings.backup_backing_up)
    state.lastBackupAt > 0 -> stringResource(MR.strings.backup_last_at, relativeTimeSpanString(state.lastBackupAt))
    else -> stringResource(MR.strings.backup_none_yet)
}
