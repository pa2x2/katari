package app.katari.presentation.kit.mascot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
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
import app.katari.presentation.kit.content.LocalContentInView
import kotlinx.coroutines.delay

/**
 * Draws [drawing] with each group the art names moving as [PonMotions] says, about the pivot the art gives it. Still when
 * [moving] is false, and in a screen kept built out of view.
 */
@Composable
internal fun rememberPonPainter(drawing: PonDrawing, moving: Boolean): VectorPainter {
    val vector = drawing.vector
    val motions = remember(vector) { vector.root.motions() }
    val inView = LocalContentInView.current
    val clock = if (moving && inView && motions.isNotEmpty()) rememberPonClock(motions) else null
    // Each drawing gets its own painter: a vector's tree can't change shape in place, since Compose's vector group
    // overwrites a child where a new one is inserted, so a face changed in place would lose parts of the new one.
    return key(vector) {
        rememberVectorPainter(
            defaultWidth = vector.defaultWidth,
            defaultHeight = vector.defaultHeight,
            viewportWidth = vector.viewportWidth,
            viewportHeight = vector.viewportHeight,
            name = vector.name,
            autoMirror = false,
        ) { _, _ -> PonGroup(vector.root, clock, alpha = 1f) }
    }
}

// Milliseconds since Pon started moving, a frame at a time while a part moves. While none does, as between blinks, it
// asks for no frames: on Linux every frame holds the AWT lock through vsync, and clicks wait behind it.
@Composable
private fun rememberPonClock(motions: List<PonMotion>): State<Long> {
    val millis = remember { mutableLongStateOf(0L) }
    LaunchedEffect(motions) {
        val start = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it - start }
            millis.longValue = now
            val still = motions.minOf { it.stillFor(now) }
            if (still > 0) delay(still)
        }
    }
    return millis
}

private fun VectorGroup.motions(): List<PonMotion> = buildList {
    PonMotions[name]?.let(::add)
    for (node in this@motions) if (node is VectorGroup) addAll(node.motions())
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
