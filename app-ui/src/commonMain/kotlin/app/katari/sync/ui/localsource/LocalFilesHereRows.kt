package app.katari.sync.ui.localsource

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.CloudDownload
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Storage
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.ToggleRow
import app.katari.sync.client.localsource.LocalDownloadsSize
import app.katari.sync.client.localsource.LocalTitlesSize
import eu.kanade.presentation.more.settings.Preference
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.fileSize
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.shortFileSize
import tachiyomi.presentation.core.i18n.stringResource

/** What this device has of the server's files, and whether it keeps them all. */
internal class LocalFilesHere(
    val downloads: LocalDownloadsSize,
    val keepsEverything: Boolean,
    /** Null where the storage can't tell. */
    val freeBytes: Long?,
)

internal class LocalFilesHereActions(
    val freeUpSpace: () -> Unit,
    val openDownloadRules: () -> Unit,
    val keepEverything: (Boolean) -> Unit,
)

/** The files that come to this device: what was downloaded, and the two ways to have them come by themselves. */
@Composable
internal fun filesHereGroup(here: LocalFilesHere, onServer: LocalTitlesSize?, actions: LocalFilesHereActions) =
    Preference.PreferenceGroup(
        title = stringResource(MR.strings.sync_local_files_here),
        preferenceItems = listOfNotNull(
            here.downloads.takeIf { it.ofFiles > 0 }?.let { downloads ->
                Preference.PreferenceItem.CustomPreference(title = "downloaded") {
                    DownloadedRow(downloads, actions.freeUpSpace)
                }
            },
            Preference.PreferenceItem.CustomPreference(title = "download-new") {
                SettingsRow(
                    title = stringResource(MR.strings.pref_download_new),
                    subtitle = stringResource(MR.strings.sync_local_files_rules_summary),
                    icon = MaterialSymbols.Rounded.Download,
                    // Everything comes, whatever the rules say
                    enabled = !here.keepsEverything,
                    onClick = actions.openDownloadRules,
                    opensPage = true,
                )
            },
            Preference.PreferenceItem.CustomPreference(title = "keep-everything") {
                val sizes = listOfNotNull(
                    onServer?.bytes?.let { stringResource(MR.strings.sync_local_files_on_server, shortFileSize(it)) },
                    here.freeBytes?.let { stringResource(MR.strings.disk_space_free, shortFileSize(it)) },
                )
                ToggleRow(
                    title = stringResource(MR.strings.sync_local_files_keep_everything),
                    checked = here.keepsEverything,
                    onCheckedChange = actions.keepEverything,
                    subtitle = listOf(
                        sizes.joinToLine(),
                        stringResource(MR.strings.sync_local_files_keep_everything_joins),
                    ).filter { it.isNotEmpty() }.joinToString("\n"),
                    icon = MaterialSymbols.Rounded.CloudDownload,
                )
            },
        ),
    )

@Composable
private fun DownloadedRow(downloads: LocalDownloadsSize, onFreeUpSpace: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val files = pluralStringResource(
        MR.plurals.count_of_files,
        downloads.ofFiles,
        downloads.files,
        downloads.ofFiles,
    )
    SettingsRow(
        title = stringResource(MR.strings.sync_local_files_downloaded),
        subtitle = if (downloads.files == 0) files else joinToLine(files, fileSize(downloads.bytes)),
        icon = MaterialSymbols.Rounded.Storage,
        trailing = if (downloads.removableFiles == 0) {
            null
        } else {
            {
                Button(
                    label = stringResource(MR.strings.sync_local_files_free_up),
                    onClick = { asking = true },
                    style = ButtonStyle.Tonal,
                    size = ButtonSize.Small,
                )
            }
        },
    )
    if (asking) {
        Dialog(
            onDismissRequest = { asking = false },
            title = stringResource(MR.strings.sync_local_files_free_up_title),
            confirm = DialogAction(
                stringResource(MR.strings.sync_local_files_free_up_amount, shortFileSize(downloads.removableBytes)),
                {
                    asking = false
                    onFreeUpSpace()
                },
                destructive = true,
            ),
            dismiss = DialogAction(stringResource(MR.strings.action_cancel), { asking = false }),
        ) {
            Text(
                pluralStringResource(
                    MR.plurals.sync_local_files_free_up_text,
                    downloads.removableFiles,
                    downloads.removableFiles,
                ),
            )
        }
    }
}
