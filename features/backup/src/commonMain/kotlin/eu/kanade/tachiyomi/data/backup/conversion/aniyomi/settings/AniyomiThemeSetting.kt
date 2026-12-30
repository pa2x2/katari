package eu.kanade.tachiyomi.data.backup.conversion.aniyomi.settings

import eu.kanade.tachiyomi.data.backup.conversion.ConversionReport.Item
import eu.kanade.tachiyomi.data.backup.conversion.ConversionReport.Name
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import tachiyomi.i18n.*

/**
 * Aniyomi's own colour themes aren't written, so Katari keeps its default, and the report lists the setting (D065).
 * Every other theme is Mihon's.
 */
internal fun AniyomiSettings.convertTheme() {
    val theme = (peek(THEME_KEY) as? StringPreferenceValue)?.value ?: return
    if (theme !in ANIYOMI_THEMES) return
    val _ = take(THEME_KEY)
    leaveBehind(Item(Name.Setting(THEME_KEY), MR.strings.backup_conversion_default_used))
}

private const val THEME_KEY = "pref_app_theme"

// Aniyomi's AppTheme names
private val ANIYOMI_THEMES = setOf("CLOUDFLARE", "COTTONCANDY", "DOOM", "MATRIX", "MOCHA", "SAPPHIRE")
