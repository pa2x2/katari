package app.katari.presentation.kit.mascot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.graphics.vector.Group
import androidx.compose.ui.graphics.vector.Path
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import app.katari.icons.mascot.PonDrawing

/**
 * Draws [drawing] with each group the art names moving as [PonMotions] says, about the pivot the art gives it. Still when
 * [moving] is false.
 */
@Composable
internal fun rememberPonPainter(drawing: PonDrawing, moving: Boolean): VectorPainter {
    val clock = if (moving) rememberPonClock() else null
    val vector = drawing.vector
    return rememberVectorPainter(
        defaultWidth = vector.defaultWidth,
        defaultHeight = vector.defaultHeight,
        viewportWidth = vector.viewportWidth,
        viewportHeight = vector.viewportHeight,
        name = vector.name,
        autoMirror = false,
    ) { _, _ -> PonGroup(vector.root, clock, alpha = 1f) }
}

// Milliseconds since Pon started moving, a frame at a time
@Composable
private fun rememberPonClock(): State<Long> {
    val millis = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { millis.longValue = it - start }
    }
    return millis
}

// alpha: how visible the groups around this one leave it, which a vector group can't carry, so its paths take it
@Composable
private fun PonGroup(group: VectorGroup, clock: State<Long>?, alpha: Float) {
    val placement = clock?.let { PonMotions[group.name]?.at(it.value) } ?: PonPlacement()
    val shown = alpha * placement.alpha
    Group(
        name = group.name,
        rotation = group.rotation + placement.rotation,
        pivotX = group.pivotX,
        pivotY = group.pivotY,
        scaleX = group.scaleX * placement.scaleX,
        scaleY = group.scaleY * placement.scaleY,
        translationX = group.translationX + placement.x,
        translationY = group.translationY + placement.y,
        clipPathData = group.clipPathData,
    ) {
        for (node in group) {
            when (node) {
                is VectorGroup -> PonGroup(node, clock, shown)
                is VectorPath -> Path(
                    pathData = node.pathData,
                    pathFillType = node.pathFillType,
                    name = node.name,
                    fill = node.fill,
                    fillAlpha = node.fillAlpha * shown,
                    stroke = node.stroke,
                    strokeAlpha = node.strokeAlpha * shown,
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
