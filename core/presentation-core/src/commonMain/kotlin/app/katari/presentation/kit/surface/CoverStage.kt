package app.katari.presentation.kit.surface

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex

/**
 * Where a cell of a grid lets the [OpeningCover] in it out of its own edges, which clip everything else it holds: the
 * open cover is drawn here, over the cell and the cells beside it.
 */
internal class CoverStage {
    /** Whether the keyboard is on the cell or on something in it. */
    var hasFocus by mutableStateOf(false)
        private set

    private var leaf by mutableStateOf<Leaf?>(null)
    private var coordinates: LayoutCoordinates? = null

    fun show(leaf: Leaf) {
        this.leaf = leaf
    }

    fun clear(leaf: Leaf) {
        if (this.leaf === leaf) this.leaf = null
    }

    val modifier: Modifier
        @Composable get() = Modifier
            .zIndex(if (leaf != null) 1f else 0f)
            .onPlaced { coordinates = it }
            .onFocusChanged { hasFocus = it.hasFocus }
            .drawWithContent {
                drawContent()
                val leaf = leaf ?: return@drawWithContent
                val cell = coordinates?.takeIf(LayoutCoordinates::isAttached) ?: return@drawWithContent
                val cover = leaf.cover()?.takeIf(LayoutCoordinates::isAttached) ?: return@drawWithContent
                val at = cell.localPositionOf(cover, Offset.Zero)
                translate(at.x, at.y) { leaf.draw(this, cover.size.toSize()) }
            }

    /** What an open cover draws on the stage, from the corner of where its [cover] is. */
    class Leaf(val cover: () -> LayoutCoordinates?, val draw: DrawScope.(size: Size) -> Unit)
}

internal val LocalCoverStage =
    staticCompositionLocalOf<CoverStage> { error("An OpeningCover goes in a cell of a grid") }

/** Gives [content], a cell around a cover, a stage, whose modifier goes on the cell outside of what clips it. */
@Composable
internal fun ProvideCoverStage(content: @Composable (stage: Modifier) -> Unit) {
    val stage = remember { CoverStage() }
    CompositionLocalProvider(LocalCoverStage provides stage) { content(stage.modifier) }
}
