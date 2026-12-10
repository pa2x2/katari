package eu.kanade.tachiyomi.ui.video.player.timing

import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.VolumeUp
import app.katari.icons.materialsymbols.rounded.Subtitles
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/**
 * What a timing moves against the picture, each set the same way: with the timing bar over the video, the dialog it
 * opens, and keys. [limitMs] is the furthest it moves either way; [title] names it in Settings and the dialog,
 * [notice] gives it over the video, and [icon] marks the pill a key brings up.
 */
internal enum class VideoPlayerTiming(
    val limitMs: Long,
    val title: StringResource,
    val notice: StringResource,
    val earlier: StringResource,
    val later: StringResource,
    val typeHint: StringResource,
    val icon: ImageVector,
) {
    // Well past any release's difference in intros and recaps
    Subtitles(
        limitMs = 600_000L,
        title = MR.strings.anime_subtitle_timing,
        notice = MR.strings.anime_subtitle_timing_notice,
        earlier = MR.strings.anime_subtitle_timing_earlier,
        later = MR.strings.anime_subtitle_timing_later,
        typeHint = MR.strings.anime_subtitle_timing_type_hint,
        icon = MaterialSymbols.Rounded.Subtitles,
    ),

    // Well past the delay of any sound output or a badly muxed stream
    Audio(
        limitMs = 10_000L,
        title = MR.strings.anime_audio_timing,
        notice = MR.strings.anime_audio_timing_notice,
        earlier = MR.strings.anime_audio_timing_earlier,
        later = MR.strings.anime_audio_timing_later,
        typeHint = MR.strings.anime_audio_timing_type_hint,
        icon = MaterialSymbols.AutoMirroredRounded.VolumeUp,
    ),
}

/** A step a key made to [timing]. Each is its own, so a step that leaves the timing as it was still shows it again. */
internal class TimingKeyStep(val timing: VideoPlayerTiming)
