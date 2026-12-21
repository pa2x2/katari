package app.katari.video.engine.mpv.player

import app.katari.video.engine.mpv.client.MpvClient

/** Sets up a [app.katari.video.engine.spi.VideoPlayerRole.Music] player: sound only, from a file already on disk. */
internal fun setMusicOptions(client: MpvClient) {
    OPTIONS.forEach { (name, value) -> client.setOption(name, value) }
}

private val OPTIONS = listOf(
    "vid" to "no",
    "sid" to "no",
)
