package app.katari.entry.interactions.reader.eink

import dev.icerock.moko.resources.StringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.i18n.*

/**
 * The e-ink screen switch both readers share, and how they refresh the panel while it is on. They describe the
 * device's screen, so they stay on the device that set them.
 */
class ReaderEInkPreferences(preferenceStore: PreferenceStore) {
    val screen: Preference<Boolean> = preferenceStore.getBoolean(SCREEN_KEY, false)

    /** Settled page turns from one refresh to the next. */
    val refreshInterval: Preference<Int> = preferenceStore.getInt(REFRESH_INTERVAL_KEY, 1)

    /** How long a painted flash covers the page, in milliseconds. */
    val flashDurationMillis: Preference<Int> = preferenceStore.getInt(FLASH_DURATION_KEY, FLASH_DURATION_STEP_MILLIS)

    val flashColor: Preference<EInkFlashColor> = preferenceStore.getEnum(FLASH_COLOR_KEY, EInkFlashColor.BLACK)

    companion object {
        const val SCREEN_KEY = "reader_eink_screen"

        // The comic reader's flash settings had these keys before both readers shared them
        const val REFRESH_INTERVAL_KEY = "pref_reader_flash_interval"
        const val FLASH_DURATION_KEY = "pref_reader_flash_duration"
        const val FLASH_COLOR_KEY = "pref_reader_flash_mode"

        const val FLASH_DURATION_STEP_MILLIS = 100

        /** Flash durations offered, in steps of [FLASH_DURATION_STEP_MILLIS]. */
        val FLASH_DURATION_STEPS = 1..15
        val REFRESH_INTERVAL_RANGE = 1..10
    }
}

enum class EInkFlashColor(val label: StringResource) {
    BLACK(MR.strings.pref_flash_style_black),
    WHITE(MR.strings.pref_flash_style_white),
    WHITE_BLACK(MR.strings.pref_flash_style_white_black),
}
