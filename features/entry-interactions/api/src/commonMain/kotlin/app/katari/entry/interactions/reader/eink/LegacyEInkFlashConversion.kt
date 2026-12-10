package app.katari.entry.interactions.reader.eink

import tachiyomi.core.common.preference.PreferenceStore

/**
 * Turns the comic reader's "Flash on page change" into the e-ink screen switch both readers share; its count,
 * duration and colour kept their keys. A store with the old switch replaces the new one's value, so a restored
 * backup's choice wins.
 */
object LegacyEInkFlashConversion {
    const val LEGACY_FLASH_KEY = "pref_reader_flash"

    fun convert(store: PreferenceStore) {
        val legacy = store.getBoolean(LEGACY_FLASH_KEY, false)
        if (!legacy.isSet()) return

        ReaderEInkPreferences(store).screen.set(legacy.get())
        legacy.delete()
    }
}
