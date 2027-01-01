package eu.kanade.presentation.more.settings.screen.data.destination.backups

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.theme.ContentTone
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.more.settings.screen.data.rememberBackupTimeText
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The row that opens a destination's backups, such as a destination on Restore backup or Backups on a destination's
 * page: still listing, failed with Retry, or how many it holds. One that isn't set up says [setUpHint], or why where it
 * stopped working, and offers [onSetUp].
 */
@Composable
fun DestinationBackupsRow(
    title: String,
    icon: ImageVector,
    place: BackupDestinationPlace?,
    load: BackupListLoad?,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    onSetUp: (() -> Unit)? = null,
    setUpHint: StringResource? = null,
) {
    when {
        place is BackupDestinationPlace.NeedsSetup -> SettingsRow(
            title = title,
            subtitle = stringResource(setUpHint?.takeUnless { place.isProblem } ?: place.reason),
            subtitleTone = if (place.isProblem) ContentTone.Error else ContentTone.Inherit,
            icon = icon,
            iconAlert = place.isProblem,
            trailing = onSetUp?.let { setUp ->
                {
                    Button(
                        label = stringResource(place.action),
                        onClick = setUp,
                        style = ButtonStyle.Tonal,
                        size = ButtonSize.Small,
                    )
                }
            },
            onClick = onSetUp,
        )
        load is BackupListLoad.Failed -> SettingsRow(
            title = title,
            subtitle = stringResource(MR.strings.restore_list_failed, load.message),
            subtitleTone = ContentTone.Error,
            icon = icon,
            iconAlert = true,
            trailing = {
                Button(
                    label = stringResource(MR.strings.action_retry),
                    onClick = onRetry,
                    style = ButtonStyle.Tonal,
                    size = ButtonSize.Small,
                )
            },
        )
        load is BackupListLoad.Loaded -> SettingsRow(
            title = title,
            subtitle = loadedSummary(load),
            icon = icon,
            opensPage = true,
            onClick = onOpen,
        )
        else -> SettingsRow(
            title = title,
            subtitle = stringResource(MR.strings.loading),
            icon = icon,
            opensPage = true,
            onClick = onOpen,
        )
    }
}

/** Such as "7 backups · 3 devices · newest Nov 30, 2026, 9:41 AM". */
@Composable
private fun loadedSummary(load: BackupListLoad.Loaded): String {
    val backups = load.backups
    if (backups.isEmpty()) return stringResource(MR.strings.restore_no_backups)
    val devices = backups.mapNotNull { it.device?.name }.distinct().size
    return listOfNotNull(
        pluralStringResource(MR.plurals.backup_count, backups.size, backups.size),
        pluralStringResource(MR.plurals.backup_device_count, devices, devices).takeIf { devices > 1 },
        stringResource(MR.strings.restore_newest, rememberBackupTimeText(backups.maxOf { it.madeAt })),
    ).joinToLine()
}
