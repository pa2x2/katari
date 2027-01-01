package app.katari.sync.ui.arrival

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.theme.TextRole
import app.katari.profiles.core.Profile
import app.katari.profiles.ui.components.ProfilePill
import app.katari.sync.client.arrival.ArrivedSetting
import app.katari.sync.client.arrival.KeepMine
import app.katari.sync.ui.arrival.change.ChangeLookups
import app.katari.sync.ui.arrival.change.line
import eu.kanade.presentation.more.settings.Preference
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/** What a row of arrived changes is called: its setting's or menu's name, else its Settings area, else its key. */
@Composable
internal fun ArrivedRow.title(
    settingRows: Map<String, Preference.PreferenceItem<*, *>>,
    lookups: ChangeLookups,
): String =
    newest.name(settingRows) ?: newest.areaTitle() ?: newest.key

/**
 * One setting, or a menu's changes, with whose it is ([profile], when the list shows several profiles'), what changed,
 * where it is and where it came from, and Keep mine until it is kept, then where it was kept.
 */
@Composable
internal fun ArrivedRowContent(
    row: ArrivedRow,
    title: String,
    profile: Profile?,
    onKeepMine: (settings: List<ArrivedSetting>, everywhere: Boolean) -> Unit,
) {
    val newest = row.newest
    val area = newest.areaTitle()
    val parts = row.parts.orEmpty()
    val origin = listOfNotNull(
        area.takeIf { it != title },
        stringResource(MR.strings.sync_arrived_from, newest.fromName()),
    ).joinToLine()
    // Only a row whose line names some items of a list ("and 4 more") opens
    val opens = parts.any { it.full != it.text }
    var expanded by rememberSaveable(newest.id) { mutableStateOf(false) }
    Column {
        SettingsRow(
            title = title,
            titleSuffix = profile?.let { { ProfilePill(it) } },
            subtitle = parts.takeIf { it.isNotEmpty() }?.line(title),
            below = { Text(origin, role = TextRole.Supporting) },
            trailing = when (row.keepMine) {
                KeepMine.OFFERED -> {
                    {
                        var choosing by remember { mutableStateOf(false) }
                        Box {
                            Button(
                                label = stringResource(MR.strings.sync_keep_mine),
                                onClick = { choosing = true },
                                style = ButtonStyle.Tonal,
                                size = ButtonSize.Small,
                            )
                            KeepMineMenu(choosing, { choosing = false }, count = 1) { onKeepMine(row.settings, it) }
                        }
                    }
                }
                KeepMine.KEPT_HERE -> {
                    { Text(stringResource(MR.strings.sync_kept_here), role = TextRole.Supporting) }
                }
                KeepMine.KEPT_EVERYWHERE -> {
                    { Text(stringResource(MR.strings.sync_kept_everywhere), role = TextRole.Supporting) }
                }
                KeepMine.SYNCED_AGAIN -> null
            },
            expanded = expanded.takeIf { opens },
            onClick = if (opens) {
                { expanded = !expanded }
            } else {
                null
            },
        )
        if (opens && expanded) {
            parts.forEach { part -> SettingsRow(title = part.name, subtitle = part.full) }
        }
    }
}
