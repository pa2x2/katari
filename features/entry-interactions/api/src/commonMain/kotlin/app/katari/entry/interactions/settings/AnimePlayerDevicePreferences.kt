package app.katari.entry.interactions.settings

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/**
 * Anime player settings that belong to the screen and the room rather than the viewer, so every profile shares them.
 */
class AnimePlayerDevicePreferences(
    private val preferenceStore: PreferenceStore,
) {
    val rememberBrightness: Preference<Boolean> = preferenceStore.getBoolean(REMEMBER_BRIGHTNESS_KEY, true)

    /**
     * Off where this device's hardware decoder shows a wrong picture without failing, which no engine can detect: every
     * engine then decodes video in software, from the next player made.
     */
    val hardwareDecoding: Preference<Boolean> = preferenceStore.getBoolean(HARDWARE_DECODING_KEY, true)

    /**
     * The brightness level the player last closed at, negative for extra dim: up to 100 where the player sets the
     * screen's brightness, as on Android, up to 0 where it only dims the picture, as on desktop. Unset while the player
     * follows the system's brightness and leaves the picture undimmed.
     */
    val brightnessLevel: Preference<Int> = preferenceStore.getInt(
        Preference.appStateKey(BRIGHTNESS_LEVEL_KEY),
        UNSET_BRIGHTNESS_LEVEL,
    )

    /**
     * The player's own volume in percent, up to 150 with the boost, where the player sets its own rather than the
     * device's, as on desktop.
     */
    val volumePercent: Preference<Int> = preferenceStore.getInt(Preference.appStateKey(VOLUME_PERCENT_KEY), 100)

    /** The upscaling presets the player has said drop frames on this device; it says so once for each. */
    val frameDropsShown: Preference<Set<String>> = preferenceStore.getStringSet(
        Preference.appStateKey(FRAME_DROPS_SHOWN_KEY),
        emptySet(),
    )

    /**
     * How much later the player plays the sound than the picture on the sound output keyed [outputKey], in
     * milliseconds; negative for earlier. Each output keeps its own, as the delay mostly comes from where the sound
     * plays, such as earbuds or a soundbar.
     */
    fun audioTiming(
        outputKey: String,
    ): Preference<Long> = preferenceStore.getLong(AUDIO_TIMING_KEY_PREFIX + outputKey, 0L)

    companion object {
        // Below every level, extra dim's negative ones included
        const val UNSET_BRIGHTNESS_LEVEL = Int.MIN_VALUE
        const val REMEMBER_BRIGHTNESS_KEY = "anime_player_remember_brightness"
        const val HARDWARE_DECODING_KEY = "anime_player_hardware_decoding"
        private const val BRIGHTNESS_LEVEL_KEY = "anime_player_brightness_level"
        private const val VOLUME_PERCENT_KEY = "anime_player_volume_percent"
        private const val AUDIO_TIMING_KEY_PREFIX = "anime_audio_timing_"
        private const val FRAME_DROPS_SHOWN_KEY = "anime_player_frame_drops_shown"
    }
}
