package app.katari.presentation.kit.content

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathSegment
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.color
import kotlin.math.PI
import kotlin.math.cos

/** [icon] with its separate shapes, such as a sparkle's stars, shrinking and growing in turn while it shows. */
@Composable
internal fun TwinklingIcon(
    icon: ImageVector,
    contentDescription: String?,
    tone: ContentTone,
    modifier: Modifier = Modifier,
) {
    val color = tone.color(fallback = LocalContentColor.current)
    val shapes = remember(icon) { icon.shapes() }
    val twinkle = rememberTwinkle()
    Box(
        modifier
            .size(KatariTheme.sizes.icon)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics {
                        this.contentDescription = contentDescription
                        role = Role.Image
                    }
                } else {
                    Modifier
                },
            )
            .drawBehind { drawShapes(shapes, color, twinkle) },
    )
}

/**
 * Where a twinkle stands, from 0 to 1 and round again. It is read where the icon is drawn, so a twinkle redraws the
 * icon without recomposing it, which accessibility services would hear as a change each frame.
 */
@Composable
internal fun rememberTwinkle(): State<Float> = rememberInfiniteTransition(label = "twinkle").animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(TWINKLE_MILLIS, easing = LinearEasing), RepeatMode.Restart),
    label = "twinkle-progress",
)

/**
 * Draws [shapes] in [color], each scaled about its centre by where [twinkle] stands for it, or at full size without
 * one. With [outline], each is first stroked [outlineWidth] pixels wide in it, as outlined text is.
 */
internal fun DrawScope.drawShapes(
    shapes: IconShapes,
    color: Color,
    twinkle: State<Float>?,
    outline: Color? = null,
    outlineWidth: Float = 0f,
) {
    val toSize = size.width / shapes.viewport.width
    scale(toSize, size.height / shapes.viewport.height, pivot = Offset.Zero) {
        shapes.shapes.forEachIndexed { index, shape ->
            val shown = twinkle?.let { twinkleScale(it.value, index, shapes.shapes.size) } ?: 1f
            scale(shown, pivot = shape.pivot) {
                if (outline != null) drawPath(shape.path, outline, style = Stroke(outlineWidth / (toSize * shown)))
                drawPath(shape.path, color)
            }
        }
    }
}

/** How large the shape at [index] of [count] is drawn when a twinkle stands at [progress]: each dips once, in turn. */
private fun twinkleScale(progress: Float, index: Int, count: Int): Float {
    val phase = (progress - index.toFloat() / count).mod(1f)
    val dip = 0.5f - 0.5f * cos(2 * PI * phase).toFloat()
    return 1f - (1f - SMALLEST_SCALE) * dip
}

/** An icon's separate shapes in its viewport's units, largest first. */
internal class IconShapes(val viewport: Size, val shapes: List<IconShape>)

/** One shape of an icon and the centre it is scaled about. */
internal class IconShape(val path: Path, val pivot: Offset)

/**
 * Splits this vector into the shapes it draws apart from each other. A contour that lies within a larger one's bounds,
 * such as a star's hollow, belongs to that shape, so it keeps cutting it. Groups' transforms are left out: the icon
 * sets are drawn without any.
 */
internal fun ImageVector.shapes(): IconShapes {
    val contours = root.paths().flatMap { vectorPath ->
        val whole = vectorPath.pathData.toPath().apply { fillType = vectorPath.pathFillType }
        whole.contours()
    }.sortedByDescending { it.getBounds().width * it.getBounds().height }
    val groups = mutableListOf<Pair<Rect, Path>>()
    contours.forEach { contour ->
        val bounds = contour.getBounds()
        val owner = groups.firstOrNull { (outer, _) -> outer.contains(bounds) }
        if (owner != null) {
            owner.second.addPath(contour)
        } else {
            groups += bounds to Path().apply {
                fillType = contour.fillType
                addPath(contour)
            }
        }
    }
    return IconShapes(
        viewport = Size(viewportWidth, viewportHeight),
        shapes = groups.map { (bounds, path) -> IconShape(path, bounds.center) },
    )
}

private fun VectorGroup.paths(): List<VectorPath> = flatMap { node ->
    when (node) {
        is VectorGroup -> node.paths()
        is VectorPath -> listOf(node)
    }
}

private fun Path.contours(): List<Path> {
    val contours = mutableListOf<Path>()
    var current: Path? = null
    for (segment in iterator()) {
        val points = segment.points
        when (segment.type) {
            PathSegment.Type.Move -> current = Path().apply {
                fillType = this@contours.fillType
                moveTo(points[0], points[1])
            }.also(contours::add)
            PathSegment.Type.Line -> current?.lineTo(points[2], points[3])
            PathSegment.Type.Quadratic -> current?.quadraticTo(points[2], points[3], points[4], points[5])
            PathSegment.Type.Cubic ->
                current?.cubicTo(points[2], points[3], points[4], points[5], points[6], points[7])
            PathSegment.Type.Close -> current?.close()
            // Conics come out as quadratics by default, and Done ends the iteration
            PathSegment.Type.Conic, PathSegment.Type.Done -> Unit
        }
    }
    return contours.filterNot { it.getBounds().isEmpty }
}

private fun Rect.contains(other: Rect) =
    other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom

private const val TWINKLE_MILLIS = 1500

private const val SMALLEST_SCALE = 0.35f
