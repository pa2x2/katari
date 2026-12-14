package app.katari.entry.interactions.translate

import app.katari.entry.interactions.chapterwork.EntryChapterWorkPreferences
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

class EntryTranslatePreferences(
    preferenceStore: PreferenceStore,
) : EntryChapterWorkPreferences {
    override val newChapters: Preference<Boolean> = preferenceStore.getBoolean("translate_new_chapters", false)

    override val aheadWhileReading: Preference<Int> = preferenceStore.getInt("translate_ahead_while_reading", 0)

    override val onlyWhileCharging: Preference<Boolean> =
        preferenceStore.getBoolean("translate_only_while_charging", false)

    /** Chapters translated by an engine that sends text over the network wait for Wi-Fi. */
    override val onlyOverWifi: Preference<Boolean> = preferenceStore.getBoolean("translate_only_over_wifi", true)

    override val queuePaused: Preference<Boolean> = preferenceStore.getBoolean("translate_queue_paused", false)
}
