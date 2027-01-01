package eu.kanade.tachiyomi.ui.video.player.stats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.katari.video.engine.spi.stats.DecoderStats
import app.katari.video.engine.spi.stats.HdrFormat
import app.katari.video.engine.spi.stats.PictureStats
import app.katari.video.engine.spi.stats.SoundStats
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.video.player.picture.VideoShownSize
import tachiyomi.i18n.*
import tachiyomi.i18n.locale.formatLocale
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat

/** One line of the stats: what it tells, its value and, for one that keeps changing, how the value went. */
internal data class VideoPlayerStatsLine(
    val name: String,
    val value: String,
    val history: List<Float>? = null,
)

/** What the screen, rather than the player, knows of what plays. */
internal data class VideoPlayerStatsSetting(
    val shown: VideoShownSize?,
    /** The name of the upscaling running; null when none is. */
    val upscaling: String?,
    /** The height the playing quality goes by, among the [qualities] there are to pick from. */
    val quality: Int?,
    val qualities: Int,
    /** The quality follows the connection rather than a pick. */
    val autoQuality: Boolean,
    /** The app's own player plays where there is another to choose, so the line says which this is. */
    val namesBuiltIn: Boolean,
)

/** The stats as lines to show or copy, without those the player doesn't know. */
@Composable
internal fun videoPlayerStatsLines(
    reading: VideoPlayerStatsReading,
    setting: VideoPlayerStatsSetting,
): List<VideoPlayerStatsLine> {
    val stats = reading.stats
    return listOfNotNull(
        stats.picture?.let { statsLine(MR.strings.anime_playback_picture, pictureParts(it)) },
        setting.shown?.let { shown ->
            statsLine(
                MR.strings.playback_stats_shown_at,
                listOfNotNull(resolution(shown.shownWidth, shown.shownHeight), setting.upscaling),
            )
        },
        stats.decoder?.let { statsLine(MR.strings.playback_stats_decoder, decoderParts(it)) },
        statsLine(
            MR.strings.playback_stats_dropped,
            listOf(
                pluralStringResource(
                    MR.plurals.playback_stats_frames,
                    reading.droppedFrames.toInt(),
                    reading.droppedFrames.toInt(),
                ),
            ),
        ),
        stats.sound?.let { statsLine(MR.strings.anime_playback_audio, soundParts(it)) },
        statsLine(MR.strings.anime_playback_stream, streamParts(stats.container, setting)),
        stats.pictureBitrate?.let { statsLine(MR.strings.playback_stats_bitrate, listOf(bitrateLabel(it))) },
        stats.connectionBitrate?.let {
            statsLine(MR.strings.playback_stats_connection, listOf(bitrateLabel(it)), reading.connectionHistory)
        },
        statsLine(
            MR.strings.playback_stats_buffer,
            listOf(stringResource(MR.strings.seconds_value, number(reading.bufferedMs / MS_PER_SECOND, digits = 0))),
            reading.bufferHistory,
        ),
        statsLine(
            MR.strings.player,
            listOfNotNull(
                if (setting.namesBuiltIn) stringResource(MR.strings.anime_player_engine_built_in) else null,
                stats.engine,
            ),
        ),
    )
}

@Composable
private fun statsLine(
    name: StringResource,
    parts: List<String>,
    history: List<Float>? = null,
): VideoPlayerStatsLine? {
    if (parts.isEmpty()) return null
    return VideoPlayerStatsLine(stringResource(name), parts.joinToLine(), history)
}

@Composable
private fun pictureParts(picture: PictureStats): List<String> = listOfNotNull(
    resolution(picture.width, picture.height),
    picture.frameRate?.let { stringResource(MR.strings.frames_per_second, number(it, digits = 3)) },
    picture.mimeType?.let { mimeType -> listOfNotNull(codecName(mimeType), picture.profile).joinToString(" ") },
    picture.bitDepth?.let { stringResource(MR.strings.bit_depth, it) },
    when (picture.hdr) {
        HdrFormat.Hdr10 -> "HDR10"
        HdrFormat.Hlg -> "HLG"
        null -> null
    },
)

@Composable
private fun decoderParts(decoder: DecoderStats): List<String> = listOfNotNull(
    decoder.hardware?.let { hardware ->
        stringResource(if (hardware) MR.strings.playback_stats_hardware else MR.strings.playback_stats_software)
    },
    decoder.name,
)

@Composable
private fun soundParts(sound: SoundStats): List<String> = listOfNotNull(
    sound.mimeType?.let(::codecName),
    when (val channels = sound.channelCount) {
        null -> null
        1 -> stringResource(MR.strings.playback_stats_mono)
        2 -> stringResource(MR.strings.playback_stats_stereo)
        else -> surroundLayoutName(channels)
    },
    sound.sampleRate?.let { stringResource(MR.strings.kilohertz, number(it / HZ_PER_KHZ, digits = 3)) },
)

@Composable
private fun streamParts(container: String?, setting: VideoPlayerStatsSetting): List<String> = listOfNotNull(
    container,
    setting.quality?.takeIf { setting.qualities > 1 }?.let { height ->
        pluralStringResource(
            MR.plurals.playback_stats_quality_of,
            setting.qualities,
            "${height}p",
            setting.qualities,
        )
    },
    if (setting.qualities > 1 && setting.autoQuality) {
        stringResource(MR.strings.anime_playback_quality_auto)
    } else {
        null
    },
)

@Composable
private fun bitrateLabel(bitsPerSecond: Long): String {
    val megabits = bitsPerSecond / BITS_PER_MBIT
    return when {
        megabits >= 10 -> stringResource(MR.strings.megabits_per_second, number(megabits, digits = 0))
        megabits >= 1 -> stringResource(MR.strings.megabits_per_second, number(megabits, digits = 1, fixed = true))
        else -> stringResource(MR.strings.kilobits_per_second, number(bitsPerSecond / BITS_PER_KBIT, digits = 0))
    }
}

/** [value] with up to [digits] decimals, or always that many when [fixed], so a changing value keeps its width. */
@Composable
private fun number(value: Double, digits: Int, fixed: Boolean = false): String {
    val format = remember(digits, fixed) {
        NumberFormat.getNumberInstance(formatLocale()).apply {
            maximumFractionDigits = digits
            if (fixed) minimumFractionDigits = digits
        }
    }
    return format.format(value)
}

private fun resolution(width: Int, height: Int) = "$width×$height"

private const val MS_PER_SECOND = 1_000.0
private const val HZ_PER_KHZ = 1_000.0
private const val BITS_PER_KBIT = 1_000.0
private const val BITS_PER_MBIT = 1_000_000.0
