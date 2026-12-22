package app.katari.presentation.kit.field

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

/**
 * One of Material's pickers, whose cells and clock are of a fixed size: drawn smaller as a whole where the room is
 * narrower than its [width], and with its text growing only as far as the cells hold it, rather than cut at the edge.
 */
@Composable
internal fun FittingPicker(width: Dp, modifier: Modifier = Modifier, picker: @Composable () -> Unit) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.TopCenter) {
        val density = LocalDensity.current
        val scale = (maxWidth / width).coerceAtMost(1f)
        CompositionLocalProvider(
            LocalDensity provides Density(
                density = density.density * scale,
                fontScale = density.fontScale.coerceAtMost(MAX_FONT_SCALE),
            ),
            content = picker,
        )
    }
}

// The clock's two large digits fill their field at this size
private const val MAX_FONT_SCALE = 1.2f
