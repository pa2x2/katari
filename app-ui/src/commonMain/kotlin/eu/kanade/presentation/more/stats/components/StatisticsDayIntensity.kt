package eu.kanade.presentation.more.stats.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.ceil

/** Levels are relative to the busiest day shown, so a light reader's calendar still shows contrast. */
internal fun dayIntensityColor(duration: Long, maxDuration: Long, color: Color, emptyColor: Color): Color {
    if (duration <= 0L || maxDuration <= 0L) return emptyColor
    val level = ceil(duration.toDouble() * DAY_INTENSITY_LEVELS / maxDuration).toInt()
        .coerceIn(1, DAY_INTENSITY_LEVELS)
    return dayLevelColor(level, color, emptyColor)
}

// Blending from the empty cell keeps the lowest level distinct on both light and dark surfaces.
internal fun dayLevelColor(level: Int, color: Color, emptyColor: Color): Color =
    if (level == 0) emptyColor else lerp(emptyColor, color, LEVEL_FRACTIONS[level - 1])

internal const val DAY_INTENSITY_LEVELS = 4
private val LEVEL_FRACTIONS = floatArrayOf(0.35f, 0.55f, 0.78f, 1f)
