package app.katari.video.engine.mpv.system.linux

import app.katari.core.common.platform.LinuxApi
import app.katari.video.engine.mpv.audio.AudioOutputWatch
import app.katari.video.engine.mpv.audio.PulseAudioOutputWatch
import app.katari.video.engine.mpv.client.LibMpv
import app.katari.video.engine.mpv.render.MemoryFrames
import app.katari.video.engine.mpv.render.SoftwareFrames
import app.katari.video.engine.mpv.render.gl.EglContext
import app.katari.video.engine.mpv.render.gl.EglFrames
import app.katari.video.engine.mpv.system.MpvSystem
import com.sun.jna.Pointer
import kotlin.concurrent.thread

/**
 * Linux: mpv renders with OpenGL off any window ([EglFrames]), where VA-API's frames need no copy and the GPU scales,
 * and with its software renderer where that can't start. The sound's output is watched through the PulseAudio server
 * that PulseAudio or PipeWire runs ([PulseAudioOutputWatch]).
 */
@LinuxApi
internal object LinuxMpvSystem : MpvSystem {
    override fun createFrames(mpv: LibMpv, handle: Pointer): MemoryFrames? =
        (if (rendersOnGpu) EglFrames.create(mpv, handle) else null) ?: SoftwareFrames.create(mpv, handle)

    // On a thread of its own: making a context current, then none, on a thread Compose draws on would unbind Compose's
    override val rendersOnGpu: Boolean by lazy {
        var gpu = false
        thread(name = "mpv GPU check") {
            gpu = EglContext.create()?.let { context ->
                context.destroy()
                true
            } ?: false
        }.join()
        gpu
    }

    override fun audioOutputWatch(onOutputLost: () -> Unit): AudioOutputWatch = PulseAudioOutputWatch(onOutputLost)
}
