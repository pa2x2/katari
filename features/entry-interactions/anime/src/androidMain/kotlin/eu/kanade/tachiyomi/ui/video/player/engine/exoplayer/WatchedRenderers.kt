package eu.kanade.tachiyomi.ui.video.player.engine.exoplayer

import android.content.Context
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.text.TextOutput

/**
 * How late the watched player's subtitles show and its sound plays. The UI thread sets them and the playback thread
 * reads them as it renders: the subtitle delay shows by the next frame, or within a second while paused, when ExoPlayer
 * renders less often, and the audio delay from the next sound decoded, behind what the output already holds.
 */
internal class WatchedDelays {
    @Volatile
    var subtitleUs: Long = 0L

    @Volatile
    var audioUs: Long = 0L
}

/**
 * The default renderers, with every text renderer shown late and the sound played late by [delays]. Media3 has no
 * subtitle or audio offset, so the text renderer is handed the playback position moved back by the subtitle delay
 * ([DelayedSubtitleRenderer]), and the sound is moved along its timeline by the audio delay ([DelayedAudioSink]).
 */
@OptIn(markerClass = [UnstableApi::class])
internal class WatchedRenderersFactory(
    context: Context,
    private val delays: WatchedDelays,
) : DefaultRenderersFactory(context) {
    override fun buildTextRenderers(
        context: Context,
        output: TextOutput,
        outputLooper: Looper,
        extensionRendererMode: Int,
        out: ArrayList<Renderer>,
    ) {
        val built = ArrayList<Renderer>()
        super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, built)
        built.mapTo(out) { DelayedSubtitleRenderer(it, delays) }
    }

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean,
    ): AudioSink? = super.buildAudioSink(context, enableFloatOutput, enableAudioOutputPlaybackParams)
        ?.let { DelayedAudioSink(it, delays) }
}
