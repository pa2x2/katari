package app.katari.video.engine.mpv.player

import app.katari.video.engine.mpv.client.MpvSession
import app.katari.video.engine.mpv.client.MpvSessionHost
import app.katari.video.engine.mpv.proxy.LocalMediaFiles
import app.katari.video.engine.mpv.proxy.PathLocalMediaFiles
import app.katari.video.engine.mpv.session.DesktopMpvSession
import app.katari.video.engine.mpv.system.MpvSystem
import java.io.File

/**
 * mpv on the desktop: the libmpv the app carries through JNA, an instance per player, drawing into Compose. The watched
 * player pauses when the sound's output goes away ([DesktopWatchedPlaybackHolds]).
 */
internal class DesktopMpvPlatform(
    override val shaderCache: File,
    private val system: MpvSystem,
) : MpvPlatform {
    override val localMedia: LocalMediaFiles = PathLocalMediaFiles()

    override val pictureShaders: Boolean get() = system.rendersOnGpu

    override fun openSession(host: MpvSessionHost): MpvSession = DesktopMpvSession(host, system)

    override fun holdPlayback(listener: WatchedPlaybackHolds.Listener): WatchedPlaybackHolds =
        DesktopWatchedPlaybackHolds(system, listener)
}
