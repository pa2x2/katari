package eu.kanade.tachiyomi.data.backup.conversion.mihon

import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.model.TabletUiMode
import eu.kanade.tachiyomi.data.backup.conversion.ConversionReport.Item
import eu.kanade.tachiyomi.data.backup.conversion.ConversionReport.Name
import eu.kanade.tachiyomi.data.backup.conversion.ConvertedSettings
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.*

/**
 * Mihon's app settings as Katari's, as the Mihon family and the Aniyomi family keep them. Only what the backup holds is
 * written: a setting it lacks takes Katari's default, not Mihon's (D041). A setting Katari has nothing for is listed by
 * its key without its private mark.
 */
internal fun convertMihonSettings(backedUp: List<BackupPreference>): ConvertedSettings {
    val preferences = mutableListOf<BackupPreference>()
    val carried = mutableListOf<Item>()
    val leftBehind = mutableListOf<Item>()
    fun leaveBehind(key: String, reason: StringResource) {
        leftBehind += Item(key, reason)
    }

    backedUp.forEach { preference ->
        val key = preference.key
        // A private setting has the same meaning as the one of the same name
        val name = Preference.stripPrivateKey(key)
        when {
            Preference.isAppState(key) || key in MihonSettings.IGNORED -> Unit
            key in MihonSettings.CONSENT -> leaveBehind(key, MR.strings.backup_conversion_consent_not_carried)
            MihonSettings.isTrackerSetting(key, name) -> leaveBehind(name, MR.strings.backup_conversion_no_trackers)
            name in MihonSettings.CARRIED -> {
                preferences += preference
                carried += Item(Name.Setting(name))
            }
            name in MihonSettings.CARRIED_UNLISTED -> preferences += preference
            name in MihonSettings.NO_COUNTERPART || name in ForkSettings.NO_COUNTERPART ->
                leaveBehind(name, MR.strings.backup_conversion_no_counterpart)
            else -> {
                val renamed = MihonSettings.renamed(preference)
                if (renamed == null) {
                    // A key no table knows, named by its key (D048, D118)
                    leaveBehind(key, MR.strings.backup_conversion_unknown_setting)
                } else {
                    preferences += renamed
                    val note = preference.tabletUiModeNote()
                    carried += renamed.map { Item(Name.Setting(it.key), note) }
                }
            }
        }
    }
    return ConvertedSettings(preferences, carried, leftBehind)
}

private fun BackupPreference.tabletUiModeNote(): StringResource? {
    if (key != MihonSettings.TABLET_UI_MODE_KEY) return null
    val mode = (value as? StringPreferenceValue)?.value
    return MR.strings.backup_conversion_tablet_ui_automatic.takeIf { TabletUiMode.entries.none { it.name == mode } }
}
