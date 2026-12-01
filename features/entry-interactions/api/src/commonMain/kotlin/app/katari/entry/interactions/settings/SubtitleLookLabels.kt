package app.katari.entry.interactions.settings

import app.katari.entry.interactions.settings.AnimePlayerPreferences.Companion.BUILT_IN_SUBTITLE_TEXT_SIZE
import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.entry.model.SubtitlePosition
import tachiyomi.domain.entry.model.SubtitleTextEdge
import tachiyomi.i18n.*
import kotlin.math.roundToInt

/*
 * How the subtitle editor names a subtitle look's values, which Changed on other devices tells the default look's
 * changes with too.
 */

val SubtitlePosition.label: StringResource
    get() = when (this) {
        SubtitlePosition.TOP_LEFT -> MR.strings.anime_playback_subtitle_position_top_left
        SubtitlePosition.TOP_CENTER -> MR.strings.anime_playback_subtitle_position_top_center
        SubtitlePosition.TOP_RIGHT -> MR.strings.anime_playback_subtitle_position_top_right
        SubtitlePosition.MIDDLE_LEFT -> MR.strings.anime_playback_subtitle_position_middle_left
        SubtitlePosition.MIDDLE_CENTER -> MR.strings.anime_playback_subtitle_position_middle_center
        SubtitlePosition.MIDDLE_RIGHT -> MR.strings.anime_playback_subtitle_position_middle_right
        SubtitlePosition.BOTTOM_LEFT -> MR.strings.anime_playback_subtitle_position_bottom_left
        SubtitlePosition.BOTTOM_CENTER -> MR.strings.anime_playback_subtitle_position_bottom_center
        SubtitlePosition.BOTTOM_RIGHT -> MR.strings.anime_playback_subtitle_position_bottom_right
    }

val SubtitleTextEdge.label: StringResource
    get() = when (this) {
        SubtitleTextEdge.NONE -> MR.strings.anime_playback_subtitle_text_edge_none
        SubtitleTextEdge.OUTLINE -> MR.strings.anime_playback_subtitle_text_edge_outline
        SubtitleTextEdge.SHADOW -> MR.strings.anime_playback_subtitle_text_edge_shadow
    }

/** A subtitle text size, a share of the picture's height, as the percentage of the built-in size it is shown as. */
fun subtitleTextSizePercent(textSize: Float): Int = (textSize / BUILT_IN_SUBTITLE_TEXT_SIZE * 100f).roundToInt()

/** A background opacity from 0 to 1 as the whole percentage it is shown as. */
fun subtitleBackgroundOpacityPercent(opacity: Float): Int = (opacity * 100f).roundToInt()
