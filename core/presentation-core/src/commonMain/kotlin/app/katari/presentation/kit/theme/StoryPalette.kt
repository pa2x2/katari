package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.hct.Hct

/**
 * The colours of a shared story page, such as a statistics recap page, built from one seed colour: a cover's, or the
 * theme's primary. A page is one flat colour, deep with light text or pale with dark text. Every role sits at a fixed
 * tone, so text stays readable on the page whatever the seed; only hue and colourfulness follow it. [StoryTheme]
 * derives the kit colour roles from it; drawing on the page reads the properties here.
 */
@Immutable
data class StoryPalette(
    /** Whether the page is a deep colour with light text, rather than a pale one with dark text. */
    val isDeep: Boolean,
    val background: Color,
    /** A step from [background], for a part of the page set apart from it. */
    val shade: Color,
    val ink: Color,
    val accent: Color,
    val muted: Color,
) {
    /** Accent marks that step back so a highlighted one beside them stands out. */
    val accentMuted: Color = lerp(background, accent, ACCENT_MUTED)

    /** Marks in [ink] that step back, such as the hours of a day that weren't among its busiest. */
    val inkMuted: Color = lerp(shade, ink, INK_MUTED)

    /** Track behind progress drawn in [ink], and what a figure in [ink] is compared with. */
    val inkTrack: Color = lerp(background, ink, INK_TRACK)

    /** Faint marks on the background, such as hours not reached yet and days outside a calendar's period. */
    val inkFaint: Color = lerp(background, ink, INK_FAINT)

    /** Labels for days outside the period a calendar covers. */
    val mutedFaint: Color = lerp(background, muted, MUTED_FAINT)

    /** This page's colours for a part of it filled with [accent]. */
    val onAccent: StoryPalette get() = part(accent)

    /** This page's colours for a part of it filled with [ink]. */
    val onInk: StoryPalette get() = part(ink)

    private fun part(fill: Color) =
        StoryPalette(
            !isDeep,
            background = fill,
            shade = fill,
            ink = background,
            accent = background,
            muted = background,
        )

    companion object {
        /** The app theme's primary colour, for a story without a cover to take one from. */
        val appSeed: Int
            @Composable
            get() = KatariTheme.colors.primary.toArgb()

        /** @param hueShift how far round the colour circle, in degrees, the page steps from its seed. */
        fun fromSeed(seedArgb: Int, deep: Boolean, hueShift: Double = 0.0): StoryPalette {
            val seed = Hct.fromInt(seedArgb)
            val hue = (seed.hue + hueShift + 360.0) % 360.0
            val chroma = (seed.chroma * CHROMA_BOOST).coerceIn(MIN_CHROMA, MAX_CHROMA)
            fun tone(chroma: Double, tone: Double) = Color(Hct.from(hue, chroma, tone).toInt())

            return if (deep) {
                // Red and orange turn brown when they're as dark as the other hues.
                val ground = if (hue in WARM_HUES) WARM_GROUND_TONE else GROUND_TONE
                StoryPalette(
                    isDeep = true,
                    background = tone(chroma, ground),
                    shade = tone(chroma, ground + SHADE_STEP),
                    ink = tone(8.0, 97.0),
                    accent = tone(maxOf(chroma, ACCENT_CHROMA), 82.0),
                    muted = tone(16.0, 87.0),
                )
            } else {
                val pale = chroma.coerceAtMost(PALE_CHROMA)
                StoryPalette(
                    isDeep = false,
                    background = tone(pale, 84.0),
                    shade = tone(pale, 77.0),
                    ink = tone(chroma.coerceAtMost(PALE_TEXT_CHROMA), 13.0),
                    accent = tone(chroma, 38.0),
                    muted = tone(chroma.coerceAtMost(PALE_TEXT_CHROMA), 30.0),
                )
            }
        }

        private const val CHROMA_BOOST = 1.3
        private const val MIN_CHROMA = 26.0
        private const val MAX_CHROMA = 64.0
        private const val ACCENT_CHROMA = 44.0
        private const val PALE_CHROMA = 40.0
        private const val PALE_TEXT_CHROMA = 30.0
        private const val GROUND_TONE = 36.0
        private const val WARM_GROUND_TONE = 40.0
        private const val SHADE_STEP = 7.0
        private val WARM_HUES = 10.0..60.0
    }
}

private const val ACCENT_MUTED = 0.45f
private const val INK_MUTED = 0.48f
private const val INK_TRACK = 0.3f
private const val INK_FAINT = 0.16f
private const val MUTED_FAINT = 0.35f

/**
 * The colours of the closed books a story page piles up, whose covers are their only colour of their own, and of the
 * page as an open book in a wide window.
 */
object StoryBookColors {
    /** Text on a book's cover colour. */
    val text: Color = Color.White

    /** The light along the top edge of a book lying down. */
    val topEdge: Color = Color.White.copy(alpha = 0.25f)

    /** The dark along its bottom edge. */
    val bottomEdge: Color = Color.Black.copy(alpha = 0.2f)

    /** The shadow a book casts on the one below it. */
    val shadow: Color = Color.Black.copy(alpha = 0.3f)

    /** The dip between the two halves of an open book, from its outside to the middle, and the light past it. */
    val fold: List<Color> = listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f))
    val foldLight: List<Color> = listOf(Color.White.copy(alpha = 0.07f), Color.Transparent)

    /**
     * The colour of a closed book whose cover's is [argb]: no lighter than white text on it can stand, and no darker
     * than its edges still show on.
     */
    fun cover(argb: Int): Color {
        val hct = Hct.fromInt(argb)
        return Color(Hct.from(hct.hue, hct.chroma, hct.tone.coerceIn(COVER_TONES)).toInt())
    }

    private val COVER_TONES = 18.0..46.0
}
