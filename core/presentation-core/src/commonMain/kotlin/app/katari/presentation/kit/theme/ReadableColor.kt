package app.katari.presentation.kit.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.materialkolor.contrast.Contrast
import com.materialkolor.hct.Hct
import com.materialkolor.ktx.toColor
import com.materialkolor.ktx.toHct

/** The contrast text needs on its fill (WCAG AA). */
internal const val TEXT_CONTRAST = 4.5

/** The contrast a shape that carries meaning, such as a progress bar, needs on its fill (WCAG AA). */
internal const val SHAPE_CONTRAST = 3.0

/**
 * This colour as content on [fill]: itself while it reaches [ratio] there, otherwise the nearest tone of its hue that
 * does, so a theme keeps its character. A see-through fill lets something else show, so nothing is known about the
 * contrast and the colour stays.
 */
internal fun Color.readableOn(fill: Color, ratio: Double = TEXT_CONTRAST): Color {
    if (fill.alpha < 1f || alpha < 1f || contrastWith(fill) >= ratio) return this
    val hct = toHct()
    val fillTone = fill.toHct().tone
    val lighter = Contrast.lighter(fillTone, ratio)
    val darker = Contrast.darker(fillTone, ratio)
    val tone = when {
        darker == UNREACHABLE_TONE -> lighter
        lighter == UNREACHABLE_TONE || hct.tone < fillTone -> darker
        else -> lighter
    }
    return if (tone == UNREACHABLE_TONE) this else Hct.from(hct.hue, hct.chroma, tone).toColor()
}

/**
 * This fill moved toward [content] in its own hue until the two fills are [ratio] apart, for a quiet shape on it, such
 * as the tile behind a row's icon or the track of a progress bar. Themes set their surface roles too close together for
 * one of those to show on every card and sheet. On a see-through fill it is a tint of [content] instead.
 */
internal fun Color.steppedToward(content: Color, ratio: Double): Color {
    if (alpha < 1f) return content.copy(alpha = SEE_THROUGH_STEP_ALPHA)
    val hct = toHct()
    val tone = if (content.toHct().tone > hct.tone) {
        Contrast.lighter(hct.tone, ratio)
    } else {
        Contrast.darker(hct.tone, ratio)
    }
    return if (tone == UNREACHABLE_TONE) this else Hct.from(hct.hue, hct.chroma, tone).toColor()
}

internal fun Color.contrastWith(other: Color): Float {
    val lighter = maxOf(luminance(), other.luminance())
    val darker = minOf(luminance(), other.luminance())
    return (lighter + 0.05f) / (darker + 0.05f)
}

// What Contrast answers when neither white nor black gets there
private const val UNREACHABLE_TONE = -1.0

private const val SEE_THROUGH_STEP_ALPHA = 0.2f

/**
 * This colour at [tone] (0 black, 100 white, its own if left out) with its hue still showing: a pale colour, such as a
 * light theme's containers, turns grey when it is only darkened. A grey stays grey.
 */
internal fun Color.vividAt(tone: Double = toHct().tone): Color {
    val hct = toHct()
    val chroma = if (hct.chroma < MIN_HUED_CHROMA) {
        hct.chroma
    } else {
        maxOf(hct.chroma, minOf(hct.chroma * CHROMA_GAIN, VIVID_CHROMA))
    }
    return Hct.from(hct.hue, chroma, tone).toColor()
}

private const val VIVID_CHROMA = 30.0
private const val CHROMA_GAIN = 3.0
