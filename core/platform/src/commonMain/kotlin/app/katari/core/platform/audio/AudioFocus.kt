package app.katari.core.platform.audio

import app.katari.core.common.platform.OptionalPlatformFacility

/**
 * The system's say over which app is heard: what plays takes the sound first, which pauses or quiets other apps, and
 * hears when another takes it. Without one, everything plays alongside everything else.
 */
@OptionalPlatformFacility
fun interface AudioFocus {
    /** The sound for one player of [sound], which takes and releases it on its own, apart from the others. */
    fun of(sound: FocusedSound): AudioFocusHold
}

enum class FocusedSound {
    /** Speech that ends by itself: other apps play on after it. */
    Speech,

    /** Music, which also loses the sound when the headphones come out. */
    Music,
}

interface AudioFocusHold {
    /**
     * Takes the sound; false when the system refuses it, as during a call. [onChange] hears, on the main thread, what
     * happens to it until [release].
     */
    fun take(onChange: (AudioFocusChange) -> Unit): Boolean

    fun release()
}

enum class AudioFocusChange {
    /** Another app took the sound for good, or the headphones came out. */
    Lost,

    /** Another sound plays instead for a while, such as a call. */
    LostForNow,

    /** Another sound plays over this one for a while, such as a navigation prompt, which asks it to be quieter. */
    Quieter,

    Regained,
}
