package app.katari.entry.interactions.enhance

import app.katari.entry.interactions.chapterwork.EntryChapterWorkPreferences
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

class EntryEnhancePreferences(
    preferenceStore: PreferenceStore,
) : EntryChapterWorkPreferences {
    override val newChapters: Preference<Boolean> = preferenceStore.getBoolean("enhance_new_chapters", false)

    override val aheadWhileReading: Preference<Int> = preferenceStore.getInt("enhance_ahead_while_reading", 0)

    override val onlyWhileCharging: Preference<Boolean> =
        preferenceStore.getBoolean("enhance_only_while_charging", false)

    // Every upscaler runs on the device, so enhancing never waits for Wi-Fi
    override val onlyOverWifi: Preference<Boolean>? = null

    override val queuePaused: Preference<Boolean> = preferenceStore.getBoolean("enhance_queue_paused", false)
}
