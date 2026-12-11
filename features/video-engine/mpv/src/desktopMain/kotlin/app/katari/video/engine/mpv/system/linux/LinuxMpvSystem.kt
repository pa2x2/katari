package app.katari.video.engine.mpv.system.linux

import app.katari.core.common.platform.LinuxApi
import app.katari.video.engine.mpv.audio.AudioOutputWatch
import app.katari.video.engine.mpv.audio.PulseAudioOutputWatch
import app.katari.video.engine.mpv.client.LibMpv
import app.katari.video.engine.mpv.render.MemoryFrames
import app.katari.video.engine.mpv.render.SoftwareFrames
import app.katari.video.engine.mpv.render.gl.EglFrames
import app.katari.video.engine.mpv.system.MpvSystem
import com.sun.jna.Pointer

/**
 * Linux: mpv renders with OpenGL off any window ([EglFrames]), where VA-API's frames need no copy and the GPU scales,
 * and with its software renderer where that can't start. The sound's output is watched through the PulseAudio server
 * that PulseAudio or PipeWire runs ([PulseAudioOutputWatch]).
 */
@LinuxApi
internal object LinuxMpvSystem : MpvSystem {
    override fun createFrames(mpv: LibMpv, handle: Pointer): MemoryFrames? =
        EglFrames.create(mpv, handle) ?: SoftwareFrames.create(mpv, handle)

    override fun audioOutputWatch(onOutputLost: () -> Unit): AudioOutputWatch = PulseAudioOutputWatch(onOutputLost)
}
