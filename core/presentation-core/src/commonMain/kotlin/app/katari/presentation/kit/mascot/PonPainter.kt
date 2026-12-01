package app.katari.presentation.kit.mascot

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.vector.Group
import androidx.compose.ui.graphics.vector.Path
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import app.katari.icons.mascot.PonDrawing

/**
 * Draws [drawing] with its named groups moving as on the website: `pon-all` breathes from the feet, `pon-tail` sways
 * and `pon-leaf` stirs, each easing to its peak and back. Origins are in the drawing's viewport units. Still when
 * [moving] is false.
 */
@Composable
internal fun rememberPonPainter(drawing: PonDrawing, moving: Boolean): VectorPainter {
    val motion = if (moving) rememberPonMotion() else null
    val vector = drawing.vector
    return rememberVectorPainter(
        defaultWidth = vector.defaultWidth,
        defaultHeight = vector.defaultHeight,
        viewportWidth = vector.viewportWidth,
        viewportHeight = vector.viewportHeight,
        name = vector.name,
        autoMirror = false,
    ) { _, _ -> PonGroup(vector.root, motion) }
}

// The tail sways with the breath; the leaf stirs on its own beat
private class PonMotion(val breath: State<Float>, val stir: State<Float>)

@Composable
private fun rememberPonMotion(): PonMotion {
    val transition = rememberInfiniteTransition(label = "Pon")
    return PonMotion(breath = transition.peak(BREATH_MILLIS), stir = transition.peak(LEAF_MILLIS))
}

// 0 at rest, 1 at the peak, halfway through each cycle
@Composable
private fun InfiniteTransition.peak(periodMillis: Int): State<Float> = animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(periodMillis / 2, easing = EaseInOut), RepeatMode.Reverse),
    label = "Pon",
)

@Composable
private fun PonGroup(group: VectorGroup, motion: PonMotion?) {
    val breath = motion?.breath?.value ?: 0f
    val (pivotX, pivotY, rotation, scaleX, scaleY) = when (group.name) {
        BREATH_GROUP -> PonGroupMotion(100f, 192f, 0f, 1f + BREATH_WIDTH * breath, 1f + BREATH_HEIGHT * breath)
        TAIL_GROUP -> PonGroupMotion(130f, 172f, TAIL_DEGREES * breath, 1f, 1f)
        LEAF_GROUP -> PonGroupMotion(98f, 33f, LEAF_DEGREES * (motion?.stir?.value ?: 0f), 1f, 1f)
        else -> PonGroupMotion(group.pivotX, group.pivotY, group.rotation, group.scaleX, group.scaleY)
    }
    Group(
        name = group.name,
        rotation = rotation,
        pivotX = pivotX,
        pivotY = pivotY,
        scaleX = scaleX,
        scaleY = scaleY,
        translationX = group.translationX,
        translationY = group.translationY,
        clipPathData = group.clipPathData,
    ) {
        for (node in group) {
            when (node) {
                is VectorGroup -> PonGroup(node, motion)
                is VectorPath -> Path(
                    pathData = node.pathData,
                    pathFillType = node.pathFillType,
                    name = node.name,
                    fill = node.fill,
                    fillAlpha = node.fillAlpha,
                    stroke = node.stroke,
                    strokeAlpha = node.strokeAlpha,
                    strokeLineWidth = node.strokeLineWidth,
                    strokeLineCap = node.strokeLineCap,
                    strokeLineJoin = node.strokeLineJoin,
                    strokeLineMiter = node.strokeLineMiter,
                    trimPathStart = node.trimPathStart,
                    trimPathEnd = node.trimPathEnd,
                    trimPathOffset = node.trimPathOffset,
                )
            }
        }
    }
}

private data class PonGroupMotion(
    val pivotX: Float,
    val pivotY: Float,
    val rotation: Float,
    val scaleX: Float,
    val scaleY: Float,
)

// The groups the art names, and how far each moves at its peak
private const val BREATH_GROUP = "pon-all"
private const val TAIL_GROUP = "pon-tail"
private const val LEAF_GROUP = "pon-leaf"
private const val BREATH_WIDTH = 0.012f
private const val BREATH_HEIGHT = 0.025f
private const val TAIL_DEGREES = 5f
private const val LEAF_DEGREES = -7f
private const val BREATH_MILLIS = 3200
private const val LEAF_MILLIS = 2600
