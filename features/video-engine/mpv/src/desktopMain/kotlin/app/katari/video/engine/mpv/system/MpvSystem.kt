package app.katari.video.engine.mpv.system

import app.katari.video.engine.mpv.audio.AudioOutputWatch
import app.katari.video.engine.mpv.client.LibMpv
import app.katari.video.engine.mpv.render.MemoryFrames
import com.sun.jna.Pointer

/** What libmpv and its rendering need of the operating system the app runs on. */
interface MpvSystem {
    /**
     * Whether mpv renders on the GPU here, where shaders run, rather than in software. Found out once, which takes a
     * moment.
     */
    val rendersOnGpu: Boolean

    /**
     * What renders on the GPU for the mpv instance [handle], called on its render thread; null where nothing does, and
     * mpv's own software renderer takes over.
     */
    fun createGpuFrames(mpv: LibMpv, handle: Pointer): MemoryFrames?

    /** A watch that calls [onOutputLost] when the sound's output device goes away, on a thread of its own. */
    fun audioOutputWatch(onOutputLost: () -> Unit): AudioOutputWatch
}
