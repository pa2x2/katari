package app.katari.entry.interactions.reader.settings

import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum

/**
 * Turns each reader's "Animate page transitions" switch into its [PageTurn]: on slides, as the switch did, and off
 * stays off. A store with the old switch replaces the new choice's value, so a restored backup's choice wins.
 */
object LegacyPageTransitionsConversion {
    const val LEGACY_MANGA_KEY = "pref_enable_transitions_key"
    const val LEGACY_BOOK_KEY = "book_document_reader_animate_pages"

    fun convert(store: PreferenceStore) {
        convert(store, LEGACY_MANGA_KEY, MangaReaderSettings.PAGE_TURN_PREFERENCE_KEY)
        convert(store, LEGACY_BOOK_KEY, BookDocumentReaderSettings.PAGE_TURN_PREFERENCE_KEY)
    }

    private fun convert(store: PreferenceStore, legacyKey: String, key: String) {
        val legacy = store.getBoolean(legacyKey, true)
        if (!legacy.isSet()) return

        store.getEnum(key, PageTurn.SLIDE).set(if (legacy.get()) PageTurn.SLIDE else PageTurn.OFF)
        legacy.delete()
    }
}
