package app.katari.presentation.kit.pager

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireLayoutCoordinates

/**
 * Marks the part of a [BookPager] page that turns as its leaf, such as a comic page's picture, while the background
 * around it stays where it is. A page that marks nothing turns whole; with two pages side by side, each marks its own.
 */
fun Modifier.pageLeaf(): Modifier = this then PageLeafElement

/**
 * A page a [BookPager] records for its leaves to show: what it draws, where it lies, and the parts it marks with
 * [pageLeaf], which are measured as a turn starts, so a zoomed page turns as it is shown.
 */
internal class PageRecording {
    // Null while the pager slides its pages rather than turning leaves, so no page holds a layer it never draws
    var layer: GraphicsLayer? = null
    var coordinates: LayoutCoordinates? = null
    val leaves = mutableListOf<PageLeafNode>()

    /** Where each part marked as the leaf lies in the page, cut to the page. */
    fun leafBounds(): List<Rect> {
        val page = coordinates?.takeIf { it.isAttached } ?: return emptyList()
        return leaves.filter { it.isAttached }.map { page.localBoundingBoxOf(it.requireLayoutCoordinates()) }
    }
}

/**
 * A page that, while [recording], records what it draws for a leaf to show, and draws nothing itself while a leaf is
 * up, which then shows it. Its content stays composed as recording starts or stops, so a page keeps what it shows,
 * such as its zoom, when the reader switches leaves on or off.
 */
@Composable
internal fun RecordedPage(state: PageTurnState, key: Any, recording: Boolean, content: @Composable () -> Unit) {
    val page = remember { PageRecording() }
    val drawing = if (recording) {
        val layer = rememberGraphicsLayer()
        DisposableEffect(state, key, page, layer) {
            page.layer = layer
            state.pages[key] = page
            onDispose {
                if (state.pages[key] === page) state.pages.remove(key)
                page.layer = null
            }
        }
        Modifier.drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            if (!state.covers) drawLayer(layer)
        }
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .onPlaced { page.coordinates = it }
            .then(drawing),
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(LocalPageRecording provides page, content)
    }
}

private val LocalPageRecording = staticCompositionLocalOf<PageRecording?> { null }

private data object PageLeafElement : ModifierNodeElement<PageLeafNode>() {
    override fun create() = PageLeafNode()

    override fun update(node: PageLeafNode) = Unit
}

internal class PageLeafNode :
    Modifier.Node(),
    CompositionLocalConsumerModifierNode {
    private var page: PageRecording? = null

    override fun onAttach() {
        page = currentValueOf(LocalPageRecording)?.also { it.leaves += this }
    }

    override fun onDetach() {
        page?.leaves?.remove(this)
        page = null
    }
}
