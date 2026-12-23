package app.katari.sync.ui.arrival

import androidx.compose.runtime.Composable
import app.katari.sync.client.arrival.ArrivedSetting
import app.katari.sync.client.arrival.KeepMine
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.ui.arrival.change.ChangeLookups
import app.katari.sync.ui.arrival.change.ChangePart
import app.katari.sync.ui.arrival.change.arrivedChanges
import eu.kanade.presentation.more.settings.Preference

/**
 * The settings one row of Changed on other devices tells, newest first: one setting, or every change to one menu in one
 * profile that stands alike for Keep mine, whichever sync brought it, as a menu's settings sync or stay as one. [parts]
 * say what changed; null when that is unknown.
 */
internal class ArrivedRow(val settings: List<ArrivedSetting>, val parts: List<ChangePart>?) {
    val newest: ArrivedSetting
        get() = settings.first()

    val keepMine: KeepMine
        get() = newest.keepMine
}

/**
 * How many settings [this] tells, as every count of arrived settings reads: a menu's row counts each change it tells,
 * not a setting that came with them but reads as before.
 */
internal fun List<ArrivedRow>.settingCount(): Int =
    sumOf { row -> if (row.newest.menu == null) 1 else row.parts?.size ?: row.settings.size }

/**
 * [changes], newest first, as the rows that tell them in that order. A row whose settings read as they did before is
 * left out: another device changed them and changed them back, or wrote the value this device read by default. So is a
 * setting this platform doesn't offer, whose change changes nothing here.
 */
@Composable
internal fun arrivedRows(
    changes: List<ArrivedSetting>,
    settingRows: Map<String, Preference.PreferenceItem<*, *>>,
    lookups: ChangeLookups,
): List<ArrivedRow> =
    changes.filter { lookups.offers(it.key) }.groupBy { setting ->
        setting.menu?.let { MenuRow(it, setting.profileId, setting.keepMine) }
            ?: setting.id
    }
        .values
        .mapNotNull { settings ->
            val parts = arrivedChanges(settings, settingRows, lookups)
            ArrivedRow(settings, parts).takeUnless { parts?.isEmpty() == true }
        }

private data class MenuRow(val menu: MenuSettings, val profileId: Long?, val keepMine: KeepMine)
