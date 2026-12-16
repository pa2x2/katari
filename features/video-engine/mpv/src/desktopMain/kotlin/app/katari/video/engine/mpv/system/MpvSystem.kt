package app.katari.video.engine.mpv.system

import app.katari.core.common.platform.DesktopOperatingSystem
import app.katari.core.common.platform.LinuxApi
import app.katari.video.engine.mpv.audio.AudioOutputWatch
import app.katari.video.engine.mpv.client.LibMpv
import app.katari.video.engine.mpv.render.MemoryFrames
import app.katari.video.engine.mpv.system.linux.LinuxMpvSystem
import com.sun.jna.Pointer

/** What libmpv and its rendering need of the operating system the app runs on. */
internal interface MpvSystem {
    /** The best of the system's renderers that starts for the mpv instance [handle], or null when none does. */
    fun createFrames(mpv: LibMpv, handle: Pointer): MemoryFrames?

    /** Whether mpv renders on the GPU here, where shaders run, rather than in software. */
    val rendersOnGpu: Boolean

    /** A watch that calls [onOutputLost] when the sound's output device goes away, on a thread of its own. */
    fun audioOutputWatch(onOutputLost: () -> Unit): AudioOutputWatch
}

@OptIn(LinuxApi::class)
internal val mpvSystem: MpvSystem by lazy {
    when (DesktopOperatingSystem.current()) {
        DesktopOperatingSystem.LINUX -> LinuxMpvSystem
    }
}
