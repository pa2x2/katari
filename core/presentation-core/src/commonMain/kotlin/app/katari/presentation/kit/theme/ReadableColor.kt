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

internal fun Color.contrastWith(other: Color): Float {
    val lighter = maxOf(luminance(), other.luminance())
    val darker = minOf(luminance(), other.luminance())
    return (lighter + 0.05f) / (darker + 0.05f)
}

// What Contrast answers when neither white nor black gets there
private const val UNREACHABLE_TONE = -1.0
