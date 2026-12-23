package app.katari.sync.ui.arrival

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.sync.client.arrival.ArrivedSetting
import app.katari.sync.ui.arrival.change.ChangeLookups
import app.katari.sync.ui.choice.settingRows
import app.katari.ui.di.LocalAppUiGraph
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.PreferenceScaffold
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.setting.settingsPageBack
import kotlin.time.Instant
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Sync → Changed on other devices: the settings other devices changed here in the last 14 days, by day, newest first,
 * each saying what changed, with Keep mine until it is kept ([ArrivedRowContent]). A menu's changes are one row, as
 * they are kept as one, dated by the newest; it opens to list them all. Whatever it lists counts as seen.
 */
class ArrivedSettingsScreen : Screen() {

    @Composable
    override fun Content() {
        val backPress = settingsPageBack()
        val model = metroViewModel<ArrivedSettingsViewModel>()
        val changes = model.changes.collectAsState().value.orEmpty()
        val lookups = LocalAppUiGraph.current.changeLookups
        LaunchedEffect(changes) { model.markSeen(changes) }
        PreferenceScaffold(
            titleRes = MR.strings.sync_arrived_title,
            onBackPressed = backPress,
            itemsProvider = { arrivedPreferences(changes, lookups, model::keepMine) },
        )
    }
}

@Composable
private fun arrivedPreferences(
    changes: List<ArrivedSetting>,
    lookups: ChangeLookups,
    onKeepMine: (List<ArrivedSetting>, Boolean) -> Unit,
): List<Preference> {
    val settingRows = settingRows()
    // Settings of several profiles say whose each is
    val profileNamed = changes.mapNotNull { it.profileId }.distinct().size > 1
    val days = arrivedRows(changes, settingRows, lookups).groupBy { row ->
        Instant.fromEpochMilliseconds(row.newest.batch).toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date
    }
    return listOf(Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.sync_arrived_note))) +
        days.map { (day, dayRows) ->
            Preference.PreferenceGroup(
                title = relativeDateText(day),
                preferenceItems = dayRows.map { row ->
                    val title = row.title(settingRows, lookups)
                    Preference.PreferenceItem.CustomPreference(title = title) {
                        val profile = row.newest.profileId?.takeIf { profileNamed }?.let(lookups::profile)
                        ArrivedRowContent(row, title, profile, onKeepMine)
                    }
                },
            )
        }
}
