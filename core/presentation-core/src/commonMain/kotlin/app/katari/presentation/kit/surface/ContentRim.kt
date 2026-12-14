package app.katari.presentation.kit.surface

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws a soft rim of [color] around everything this element draws, such as each letter, icon and track on a
 * see-through panel, so it stands out from whatever shows through the panel around it.
 */
@Composable
internal fun Modifier.contentRim(color: Color): Modifier {
    val content = rememberGraphicsLayer()
    val rim = rememberGraphicsLayer()
    return drawWithContent {
        content.record { this@drawWithContent.drawContent() }
        val spread = RIM_SPREAD.toPx()
        val blur = RIM_BLUR.toPx()
        rim.colorFilter = ColorFilter.tint(color, BlendMode.SrcIn)
        rim.renderEffect = BlurEffect(blur, blur)
        rim.record {
            RIM_DIRECTIONS.forEach { direction ->
                translate(direction.x * spread, direction.y * spread) { drawLayer(content) }
            }
        }
        drawLayer(rim)
        drawLayer(content)
    }
}

private val RIM_SPREAD = 1.dp
private val RIM_BLUR = 3.dp
private const val RIM_STEPS = 16
private val RIM_DIRECTIONS = List(RIM_STEPS) { step ->
    val angle = 2 * PI * step / RIM_STEPS
    Offset(cos(angle).toFloat(), sin(angle).toFloat())
}
