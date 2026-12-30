package app.katari.entry.interactions.book.format.html.prosechapter.css

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import kotlin.math.cos
import kotlin.math.sin

/*
 * The colours CSS gives by how light and how colourful they look, and mixes of colours. Those a screen's red, green and
 * blue can't show become the nearest ones they can.
 */

/** The colour of [function], one of `lab()`, `lch()`, `oklab()` and `oklch()`. */
internal fun labColor(function: String, arguments: ColorArguments): Long? {
    val space = if (function.startsWith("ok")) LabSpace.OKLAB else LabSpace.LAB
    val lightness =
        arguments.channels[0].toLabChannel(space.maxLightness)?.coerceIn(0f, space.maxLightness) ?: return null
    val (a, b) = if (function.endsWith("ch")) {
        val chroma = arguments.channels[1].toLabChannel(space.fullChroma) ?: return null
        val hue = Math.toRadians(
            (
                if (arguments.channels[2] ==
                    NONE
                ) {
                    0f
                } else {
                    arguments.channels[2].toHue() ?: return null
                }
                ).toDouble(),
        )
        chroma * cos(hue).toFloat() to chroma * sin(hue).toFloat()
    } else {
        val a = arguments.channels[1].toLabChannel(space.fullAxis) ?: return null
        val b = arguments.channels[2].toLabChannel(space.fullAxis) ?: return null
        a to b
    }
    val alpha = arguments.alphaByte() ?: return null
    return Color(lightness, a, b, alpha / 255f, space.colorSpace).toCssArgb()
}

/** The colour of `color-mix(in …, a 30%, b)`, mixed as the eye sees it whatever space it names. */
internal fun mixedColor(arguments: String): Long? {
    val parts = arguments.splitTopLevel(',').map(String::trim)
    if (parts.size != 3 || !parts.first().startsWith("in ")) return null
    val (first, second) = parts.drop(1).map { part ->
        val (shares, colors) = part.cssComponents().partition { it.endsWith('%') }
        val color = parseCssColor(colors.singleOrNull()) ?: return null
        val share = shares.singleOrNull()?.let {
            (it.dropLast(1).toFloatOrNull() ?: return null).coerceIn(0f, 100f) /
                100f
        }
        color to share
    }
    val firstShare = first.second ?: (1f - (second.second ?: 0.5f))
    val secondShare = second.second ?: (1f - firstShare)
    val total = firstShare + secondShare
    if (total <= 0f) return null
    val mixed = lerp(Color(first.first.toInt()), Color(second.first.toInt()), secondShare / total)
    return mixed.copy(alpha = mixed.alpha * total.coerceAtMost(1f)).toCssArgb()
}

/** @property fullAxis what `100%` stands for on the two colour axes; [fullChroma] is the same for a chroma. */
private enum class LabSpace(
    val colorSpace: ColorSpace,
    val maxLightness: Float,
    val fullAxis: Float,
    val fullChroma: Float,
) {
    LAB(ColorSpaces.CieLab, maxLightness = 100f, fullAxis = 125f, fullChroma = 150f),
    OKLAB(ColorSpaces.Oklab, maxLightness = 1f, fullAxis = 0.4f, fullChroma = 0.4f),
}

private fun String.toLabChannel(full: Float): Float? = when {
    this == NONE -> 0f
    endsWith('%') -> dropLast(1).toFloatOrNull()?.let { it / 100f * full }
    else -> toFloatOrNull()
}

private fun Color.toCssArgb(): Long = toArgb().toLong() and 0xFFFF_FFFFL

private const val NONE = "none"
