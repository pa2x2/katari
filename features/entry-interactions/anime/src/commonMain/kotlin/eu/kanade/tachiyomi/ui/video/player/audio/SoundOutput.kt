package eu.kanade.tachiyomi.ui.video.player.audio

/**
 * Where the player's sound plays: [key] tells it apart from the device's other outputs and stays the same each time it
 * is connected; [name] is what the viewer calls it, null where the platform has only the one output to tell of, as on
 * desktop.
 */
internal data class SoundOutput(
    val key: String,
    val name: String?,
)
