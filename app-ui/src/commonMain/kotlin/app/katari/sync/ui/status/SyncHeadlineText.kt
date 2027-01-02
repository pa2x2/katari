package app.katari.sync.ui.status

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Cloud
import app.katari.icons.materialsymbols.rounded.CloudDone
import app.katari.icons.materialsymbols.rounded.CloudDownload
import app.katari.icons.materialsymbols.rounded.CloudOff
import app.katari.icons.materialsymbols.rounded.CloudSync
import app.katari.icons.materialsymbols.rounded.CloudUpload
import app.katari.icons.materialsymbols.rounded.Sync
import app.katari.icons.materialsymbols.rounded.SyncDisabled
import app.katari.icons.materialsymbols.rounded.SyncProblem
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.theme.ContentTone
import app.katari.sync.client.run.SyncStep
import app.katari.ui.di.LocalAppUiGraph
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.util.relativeTimeSpanString
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** How a Sync row words [headline]. */
@Composable
fun syncHeadlineText(headline: SyncHeadline): String = when (headline) {
    SyncHeadline.NotSetUp -> stringResource(MR.strings.sync_summary_standalone)
    is SyncHeadline.NotSyncing -> if (headline.backsUp) {
        stringResource(MR.strings.sync_summary_backups_only, headline.server)
    } else {
        stringResource(MR.strings.sync_summary_not_in_use)
    }
    is SyncHeadline.Removed -> stringResource(MR.strings.sync_removed_title)
    is SyncHeadline.AccountDisabled ->
        stringResource(MR.strings.sync_status_account_disabled, headline.server.orEmpty())
    SyncHeadline.SignInAgain -> stringResource(MR.strings.sync_status_sign_in_again)
    SyncHeadline.ServerReset -> stringResource(MR.strings.sync_status_server_reset)
    SyncHeadline.AppTooOld -> stringResource(MR.strings.sync_status_app_too_old)
    is SyncHeadline.ServerTooOld -> stringResource(MR.strings.sync_status_server_too_old, headline.server)
    is SyncHeadline.ServerIsBehind -> stringResource(MR.strings.sync_status_server_too_old, headline.server)
    SyncHeadline.ChoicesWaiting -> stringResource(MR.strings.sync_status_choices)
    SyncHeadline.TokenUnreadable -> stringResource(LocalAppUiGraph.current.secretStore.texts.syncSignInUnreadable)
    is SyncHeadline.Questions ->
        pluralStringResource(MR.plurals.sync_questions_waiting, headline.count, headline.count)
    is SyncHeadline.UnreachableLong -> stringResource(
        MR.strings.sync_status_unreachable_long,
        headline.server,
        relativeTimeSpanString(headline.sinceMillis),
    )
    is SyncHeadline.HeldKinds -> stringResource(MR.strings.sync_status_held_kinds, heldKindsText(headline.kinds))
    is SyncHeadline.HeldAside ->
        pluralStringResource(MR.plurals.sync_status_held_aside, headline.count.toInt(), headline.count.toInt())
    is SyncHeadline.HeldAhead ->
        pluralStringResource(MR.plurals.sync_status_held_ahead, headline.count.toInt(), headline.count.toInt())
    is SyncHeadline.Downloading -> withPercent(MR.strings.sync_long_run_downloading, headline.percent)
    is SyncHeadline.CatchingUp -> withPercent(MR.strings.sync_long_run_catching_up, headline.percent)
    is SyncHeadline.Step -> stepText(headline.step)
    SyncHeadline.FirstDownloadWaitsForWifi -> stringResource(platformPresentation.network.syncFirstDownloadWaitsLabel)
    is SyncHeadline.Paused -> unsentText(headline.unsent, MR.strings.sync_unsent_paused)
        ?: stringResource(MR.strings.sync_status_paused)
    is SyncHeadline.ChangesWaitForWifi -> unsentText(
        headline.unsent,
        platformPresentation.network.syncUnsentWaitingNote,
    )
        ?: stringResource(platformPresentation.network.syncChangesWaitLabel)
    SyncHeadline.Syncing -> stringResource(MR.strings.sync_status_syncing)
    is SyncHeadline.Unsent -> listOf(
        pluralStringResource(MR.plurals.sync_unsent, headline.count.toInt(), headline.count.toInt()),
        headline.unreachableServer
            ?.let { stringResource(MR.strings.sync_unsent_unreachable, it) }
            ?: stringResource(MR.strings.sync_unsent_no_connection),
    ).joinToLine()
    SyncHeadline.Offline -> stringResource(MR.strings.sync_status_offline)
    is SyncHeadline.Unreachable -> stringResource(MR.strings.sync_status_unreachable, headline.server)
    is SyncHeadline.Unfinished -> unsentText(headline.unsent, MR.strings.sync_unsent_retrying)
        ?: stringResource(MR.strings.sync_status_unfinished)
    is SyncHeadline.Failed ->
        headline.lastSyncedAtMillis
            ?.let { stringResource(MR.strings.sync_status_failed_at, relativeTimeSpanString(it)) }
            ?: stringResource(MR.strings.sync_status_failed)
    is SyncHeadline.UpToDate -> {
        val upToDate = headline.atMillis
            ?.let { stringResource(MR.strings.sync_status_up_to_date_at, relativeTimeSpanString(it)) }
            ?: stringResource(MR.strings.sync_status_up_to_date)
        headline.files
            ?.let { joinToLine(upToDate, filesNoteText(it)) }
            ?: upToDate
    }
}

@Composable
private fun filesNoteText(note: SyncHeadline.FilesNote): String {
    val count = note.count.toInt()
    return when (note) {
        is SyncHeadline.FilesNote.TooLarge -> pluralStringResource(MR.plurals.sync_files_too_large, count, count)
        is SyncHeadline.FilesNote.NoRoom -> pluralStringResource(MR.plurals.sync_files_no_room, count, count)
        is SyncHeadline.FilesNote.WaitingForWifi ->
            pluralStringResource(platformPresentation.network.syncFilesWaitingPlural, count, count)
        is SyncHeadline.FilesNote.ToMove -> pluralStringResource(MR.plurals.sync_files_to_move, count, count)
        is SyncHeadline.FilesNote.MissingOnServer -> pluralStringResource(MR.plurals.sync_files_missing, count, count)
    }
}

/** [count] changes not sent yet, with why; null when there are none. */
@Composable
private fun unsentText(count: Long, because: StringResource): String? {
    if (count <= 0) return null
    return joinToLine(
        pluralStringResource(MR.plurals.sync_unsent, count.toInt(), count.toInt()),
        stringResource(because),
    )
}

@Composable
private fun withPercent(text: StringResource, percent: Int?): String =
    listOfNotNull(stringResource(text), percent?.let { stringResource(MR.strings.percent, it) }).joinToLine()

@Composable
private fun stepText(step: SyncStep): String {
    val done = step.done.toInt()
    val total = step.total.toInt()
    val percent = if (step.total > 0) (step.done * 100 / step.total).toInt() else 0
    return when (step.kind) {
        SyncStep.Kind.PREPARING -> withPercent(MR.strings.sync_long_run_preparing, percent)
        SyncStep.Kind.UPLOADING_RECORDS -> withPercent(MR.strings.sync_long_run_uploading, percent)
        SyncStep.Kind.UPLOADING_FILES -> stringResource(MR.strings.sync_status_uploading_files, done, total)
        SyncStep.Kind.DOWNLOADING_FILES -> stringResource(MR.strings.sync_status_downloading_files, done, total)
        SyncStep.Kind.DOWNLOADING_CHANGES -> withPercent(MR.strings.sync_long_run_downloading, percent)
    }
}

/** The colour role of a Sync row's subtitle: only lasting trouble is coloured; being offline is normal. */
fun SyncHeadline.tone(): ContentTone = when (this) {
    is SyncHeadline.Removed, is SyncHeadline.AccountDisabled, is SyncHeadline.UnreachableLong, is SyncHeadline.Failed,
    -> ContentTone.Error
    SyncHeadline.SignInAgain, SyncHeadline.ServerReset, SyncHeadline.AppTooOld, is SyncHeadline.ServerTooOld,
    SyncHeadline.ChoicesWaiting, SyncHeadline.TokenUnreadable, is SyncHeadline.Questions, is SyncHeadline.HeldKinds,
    is SyncHeadline.HeldAside, is SyncHeadline.HeldAhead, is SyncHeadline.Unsent, is SyncHeadline.Unfinished,
    is SyncHeadline.ServerIsBehind,
    SyncHeadline.FirstDownloadWaitsForWifi, is SyncHeadline.ChangesWaitForWifi,
    -> ContentTone.Warning
    is SyncHeadline.Downloading, is SyncHeadline.CatchingUp, is SyncHeadline.Step, SyncHeadline.Syncing ->
        ContentTone.Primary
    else -> ContentTone.Inherit
}

/** Whether sync is stopped until the person, an update or time does something, which the status card's icon marks. */
fun SyncHeadline.stopsSync(): Boolean = when (this) {
    is SyncHeadline.Removed, is SyncHeadline.AccountDisabled, is SyncHeadline.UnreachableLong, SyncHeadline.SignInAgain,
    SyncHeadline.ServerReset, SyncHeadline.AppTooOld, is SyncHeadline.ServerTooOld,
    -> true
    else -> false
}

fun SyncHeadline.icon(): ImageVector = when (this) {
    SyncHeadline.NotSetUp -> MaterialSymbols.Rounded.CloudSync
    is SyncHeadline.NotSyncing ->
        if (backsUp) MaterialSymbols.Rounded.Cloud else MaterialSymbols.Rounded.SyncDisabled
    is SyncHeadline.Removed, is SyncHeadline.AccountDisabled -> platformPresentation.device.removedIcon
    SyncHeadline.SignInAgain, SyncHeadline.ServerReset, SyncHeadline.AppTooOld, is SyncHeadline.ServerTooOld,
    SyncHeadline.ChoicesWaiting, SyncHeadline.TokenUnreadable, is SyncHeadline.Questions, is SyncHeadline.HeldKinds,
    is SyncHeadline.HeldAside, is SyncHeadline.HeldAhead, is SyncHeadline.Failed,
    is SyncHeadline.ServerIsBehind,
    -> MaterialSymbols.Rounded.SyncProblem
    is SyncHeadline.UnreachableLong, is SyncHeadline.Unsent, SyncHeadline.Offline, is SyncHeadline.Unreachable ->
        MaterialSymbols.Rounded.CloudOff
    is SyncHeadline.Downloading -> MaterialSymbols.Rounded.CloudDownload
    is SyncHeadline.CatchingUp -> MaterialSymbols.Rounded.CloudSync
    is SyncHeadline.Step -> when (step.kind) {
        SyncStep.Kind.PREPARING -> MaterialSymbols.Rounded.CloudSync
        SyncStep.Kind.UPLOADING_RECORDS, SyncStep.Kind.UPLOADING_FILES -> MaterialSymbols.Rounded.CloudUpload
        SyncStep.Kind.DOWNLOADING_FILES, SyncStep.Kind.DOWNLOADING_CHANGES -> MaterialSymbols.Rounded.CloudDownload
    }
    SyncHeadline.FirstDownloadWaitsForWifi, is SyncHeadline.ChangesWaitForWifi ->
        platformPresentation.network.unmeteredIcon
    is SyncHeadline.Paused -> MaterialSymbols.Rounded.SyncDisabled
    SyncHeadline.Syncing -> MaterialSymbols.Rounded.Sync
    is SyncHeadline.Unfinished -> MaterialSymbols.Rounded.CloudUpload
    is SyncHeadline.UpToDate -> when (files) {
        is SyncHeadline.FilesNote.WaitingForWifi -> platformPresentation.network.unmeteredIcon
        is SyncHeadline.FilesNote.TooLarge, is SyncHeadline.FilesNote.NoRoom -> MaterialSymbols.Rounded.SyncProblem
        else -> MaterialSymbols.Rounded.CloudDone
    }
}
