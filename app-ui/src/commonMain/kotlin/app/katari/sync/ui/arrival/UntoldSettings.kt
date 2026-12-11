package app.katari.sync.ui.arrival

import androidx.compose.runtime.Composable
import app.katari.sync.client.arrival.ArrivedChange
import app.katari.sync.client.arrival.ArrivedSetting
import app.katari.sync.client.arrival.KeepMine
import app.katari.sync.ui.arrival.change.arrivedChanges
import app.katari.sync.ui.choice.settingRows
import app.katari.ui.di.LocalAppUiGraph

/**
 * The [keys] Changed on other devices can't name or tell the change of, as the Settings screens this platform offers
 * stand: a setting needs a Settings row whose values it can read, a named setting
 * ([app.katari.sync.ui.arrival.change.named.NamedSettings]) or a menu of its own, unless this platform doesn't offer it
 * and the screen leaves it out. Each key is asked as the screen asks an arrived change, with both values unset, so it
 * reads its default.
 */
@Composable
fun untoldSettings(keys: Collection<String>): List<String> {
    val rows = settingRows()
    val lookups = LocalAppUiGraph.current.changeLookups
    return keys.filter { key ->
        val setting = ArrivedSetting(
            id = 0,
            profileId = null,
            key = key,
            from = null,
            batch = 0,
            keepMine = KeepMine.OFFERED,
            change = ArrivedChange(before = null, after = null),
            seen = true,
        )
        lookups.offers(key) &&
            (setting.name(rows, lookups) == null || arrivedChanges(listOf(setting), rows, lookups) == null)
    }
}
