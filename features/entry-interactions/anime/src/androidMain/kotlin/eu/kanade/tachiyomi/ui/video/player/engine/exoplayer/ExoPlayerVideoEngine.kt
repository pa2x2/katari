package eu.kanade.tachiyomi.ui.video.player.engine.exoplayer

import android.app.Application
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import app.katari.video.engine.spi.VideoEngine
import app.katari.video.engine.spi.VideoPlayerRole
import app.katari.video.engine.spi.client
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.media.copy
import eu.kanade.tachiyomi.ui.video.player.engine.exoplayer.stats.ExoPlayerStats

private const val SEEK_PREVIEW_MAX_WIDTH = 320
private const val SEEK_PREVIEW_MAX_HEIGHT = 180

/**
 * The Media3 ExoPlayer engine. Every role loads through [buildExoPlayerMediaSourceFactory] and shares [mediaCache]; the
 * watched player can boost its volume ([BoostedExoPlayer]) and move its subtitles and sound ([WatchedDelays]).
 */
internal class ExoPlayerVideoEngine(
    private val context: Application,
    private val networkHelper: NetworkHelper,
    private val mediaCache: ExoPlayerMediaCache,
    private val hardwareDecoding: () -> Boolean,
) : VideoEngine {
    override val name: String = "exoplayer"

    @OptIn(markerClass = [UnstableApi::class])
    override fun createPlayer(stream: VideoStream, role: VideoPlayerRole): VideoPlayer {
        val client = role.client(networkHelper.client)
        val mediaSourceFactory = buildExoPlayerMediaSourceFactory(context, networkHelper, client, mediaCache, stream)
        val builder = ExoPlayer.Builder(context, mediaSourceFactory)
        val delays = if (role is VideoPlayerRole.Watched) WatchedDelays() else null
        val renderersFactory = delays?.let { WatchedRenderersFactory(context, it) } ?: DefaultRenderersFactory(context)
        val decoders = ExoPlayerDecoders(hardware = hardwareDecoding())
        decoders.applyTo(renderersFactory)
        builder.setRenderersFactory(renderersFactory)
        if (role is VideoPlayerRole.Watched) {
            builder
                // The second argument hands audio focus to the player, so calls and other apps' audio pause it.
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    true,
                )
                .setHandleAudioBecomingNoisy(true)
                // Keeps the CPU and Wi-Fi up while it plays with the screen off.
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .setSeekBackIncrementMs(role.seekStepMs)
                .setSeekForwardIncrementMs(role.seekStepMs)
        }
        if (role == VideoPlayerRole.Music) {
            // The reader holds audio focus for all its tracks, so the player must not take or give it up itself.
            builder.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                false,
            )
        }
        val player = builder.build().apply {
            setStreamWithExternalAudio(mediaSourceFactory, stream)
            if (role == VideoPlayerRole.SeekPreview) {
                volume = 0f
                playWhenReady = false
                trackSelectionParameters = trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .setMaxVideoSize(SEEK_PREVIEW_MAX_WIDTH, SEEK_PREVIEW_MAX_HEIGHT)
                    .build()
            }
            if (role == VideoPlayerRole.Music) {
                trackSelectionParameters = trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
            }
        }
        return Media3VideoPlayer(
            player = if (role is VideoPlayerRole.Watched) BoostedExoPlayer(player) else player,
            stats = ExoPlayerStats(player),
            delays = delays,
            decoders = decoders,
            replaceSubtitles = { subtitles ->
                val replaced = stream.copy(subtitles = subtitles)
                val factory = buildExoPlayerMediaSourceFactory(context, networkHelper, client, mediaCache, replaced)
                player.setStreamWithExternalAudio(factory, replaced, resetPosition = false)
                // A player that stopped or failed loads the new media when it is prepared again.
                if (player.playbackState != Player.STATE_IDLE) player.prepare()
            },
        )
    }
}
