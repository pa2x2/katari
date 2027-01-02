package app.katari.sync.ui.localsource

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.CloudDone
import app.katari.icons.materialsymbols.rounded.CloudUpload
import app.katari.icons.materialsymbols.rounded.SyncProblem
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.ToggleRow
import app.katari.presentation.kit.progress.WavyProgressIndicator
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.client.localsource.LocalTitlesSize
import app.katari.sync.client.localsource.LocalTypeOnServer
import app.katari.sync.client.localsource.send.LocalSending
import app.katari.sync.ui.page.LocalSourceUse
import dev.icerock.moko.resources.PluralsResource
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.fileSize
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.shortFileSize
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The Local source page: the titles in this device's library by type, each type sent or kept here by its switch, which
 * can be set before syncing is turned on; and once it is, what this device keeps of the server's files, what the server
 * has of them and what is on its way. [filesHere] is null until it is known.
 */
@Composable
internal fun localSourcePreferences(
    use: LocalSourceUse,
    sizes: Map<EntryType, LocalTitlesSize>,
    typesSent: Set<EntryType>,
    onServer: Map<EntryType, LocalTypeOnServer>,
    onSendType: (EntryType, Boolean) -> Unit,
    filesHere: LocalFilesHere?,
    filesHereActions: LocalFilesHereActions,
): List<Preference> = listOfNotNull(
    Preference.PreferenceItem.InfoPreference(
        stringResource(
            if (use.syncs) MR.strings.sync_local_source_note else MR.strings.sync_local_source_off_note,
        ),
    ),
    Preference.PreferenceGroup(
        title = stringResource(MR.strings.sync_local_source_from_here),
        preferenceItems = EntryType.entries.map { type ->
            typeRow(type, sizes[type], sent = type in typesSent, onServer[type]?.titles ?: 0, onSendType)
        },
    ),
    if (use.syncs && filesHere != null) filesHereGroup(filesHere, use.onServer, filesHereActions) else null,
    if (use.syncs) onServerGroup(use) else null,
)

@Composable
private fun typeRow(
    type: EntryType,
    size: LocalTitlesSize?,
    sent: Boolean,
    onServer: Int,
    onSendType: (EntryType, Boolean) -> Unit,
): Preference.PreferenceItem.CustomPreference {
    val presentation = type.entryTypePresentation()
    val title = stringResource(presentation.titlesLabel)
    return Preference.PreferenceItem.CustomPreference(title = title) {
        val amount = size?.let { sizeText(it) }
        val kept = when {
            sent -> null
            onServer == 0 -> stringResource(MR.strings.sync_local_source_type_kept)
            else -> listOf(
                stringResource(MR.strings.sync_local_source_type_new_kept),
                stringResource(MR.strings.sync_local_files_on_server, onServer),
            ).joinToLine()
        }
        ToggleRow(
            title = title,
            checked = sent,
            onCheckedChange = { onSendType(type, it) },
            subtitle = listOfNotNull(amount, kept).joinToString("\n"),
            icon = presentation.badgeIcon,
        )
    }
}

@Composable
private fun onServerGroup(use: LocalSourceUse) = Preference.PreferenceGroup(
    title = stringResource(MR.strings.place_on_server),
    preferenceItems = listOfNotNull(
        use.onServer?.let { size ->
            row("titles") {
                SettingsRow(
                    title = pluralStringResource(MR.plurals.title_count, size.titles, size.titles),
                    subtitle = size.bytes?.let { fileSize(it) },
                    icon = MaterialSymbols.Rounded.CloudDone,
                )
            }
        },
        use.sending?.takeUnless { it.isDone }?.let { sending -> row("sending") { SendingRow(sending) } },
        heldRow("room", MR.plurals.sync_files_no_room, use.sending?.held?.values?.sumOf { it.withoutRoom }),
        heldRow("large", MR.plurals.sync_files_too_large, use.sending?.held?.values?.sumOf { it.tooLarge }),
    ),
)

@Composable
private fun SendingRow(sending: LocalSending) {
    val amount = stringResource(
        MR.strings.amount_of_total,
        shortFileSize(sending.sentBytes),
        shortFileSize(sending.totalBytes),
    )
    val waits = if (sending.waitsForWifi) stringResource(platformPresentation.network.waitsForUnmeteredLabel) else null
    SettingsRow(
        title = pluralStringResource(MR.plurals.sync_local_source_sending, sending.titles, sending.titles),
        subtitle = listOfNotNull(amount, waits).joinToLine(),
        icon = MaterialSymbols.Rounded.CloudUpload,
        showsProgress = true,
        below = {
            WavyProgressIndicator(
                modifier = Modifier.padding(top = KatariTheme.spacing.s),
                progress = { sending.fraction },
                running = !sending.waitsForWifi,
            )
        },
    )
}

/** Files the server didn't take, by why. */
private fun heldRow(key: String, text: PluralsResource, files: Int?): Preference.PreferenceItem.CustomPreference? {
    if (files == null || files == 0) return null
    return row(key) {
        SettingsRow(
            title = pluralStringResource(text, files, files),
            icon = MaterialSymbols.Rounded.SyncProblem,
            iconAlert = true,
        )
    }
}

private fun row(key: String, content: @Composable () -> Unit) =
    Preference.PreferenceItem.CustomPreference(title = key) { content() }

@Composable
private fun sizeText(size: LocalTitlesSize): String {
    val titles = pluralStringResource(MR.plurals.title_count, size.titles, size.titles)
    val bytes = size.bytes?.takeIf { size.titles > 0 }?.let { fileSize(it) }
    return listOfNotNull(titles, bytes).joinToLine()
}
