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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.layer.CompositingStrategy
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
 * The leaf is laid on [paper], filling the page's box as a background does, where the page draws nothing and on its
 * back, such as the colour a comic reader picks from the page's own margins; null lays it on the paper the pages are
 * read on. A leaf whose every side with background beside it is [seamless] there turns whole too, still on [paper], as
 * nothing would show where the leaf ends.
 */
fun Modifier.pageLeaf(paper: Brush? = null, seamless: PageLeafSides = PageLeafSides.None): Modifier =
    this then PageLeafElement(joins = false, paper, seamless)

/**
 * Marks a part of a [BookPager] page drawn near its [pageLeaf], such as a comic page's number under its picture, that
 * turns with the leaf while it overlaps it and stays with the background otherwise, so a turn never cuts it in two.
 */
fun Modifier.joinsPageLeaf(): Modifier = this then PageLeafElement(joins = true, paper = null, PageLeafSides.None)

/**
 * A page a [BookPager] records for its leaves to show: what it draws, where it lies, and the parts it marks with
 * [pageLeaf], which are measured as a turn starts, so a zoomed page turns as it is shown.
 */
internal class PageRecording {
    // Null while the pager slides its pages rather than turning leaves, so no page holds a layer it never draws
    var layer: GraphicsLayer? = null
    var coordinates: LayoutCoordinates? = null
    val leaves = mutableListOf<PageLeafNode>()

    /** Each part marked as the leaf, where it lies with the parts that join it there. */
    fun markedLeaves(): List<MarkedLeaf> {
        val page = coordinates?.takeIf { it.isAttached } ?: return emptyList()
        val (joining, marked) = leaves.filter { it.isAttached }.partition { it.joins }
        val joiningBounds = joining.map { page.localBoundingBoxOf(it.requireLayoutCoordinates()) }
        return marked.map { leaf ->
            val bounds = joiningBounds.fold(page.localBoundingBoxOf(leaf.requireLayoutCoordinates())) { bounds, part ->
                if (bounds.overlaps(part)) bounds.including(part) else bounds
            }
            MarkedLeaf(bounds, leaf.paper, leaf.seamless)
        }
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
            // A leaf prints the page through a clip round each band. Composited first, the page prints as one picture;
            // played back draw by draw, each draw would be clipped on its own, and a background the page draws under
            // its content would show through along every clip's anti-aliased edge. At rest it is drawn as it is, as a
            // composited page would cost a texture of its own and redraw it whenever its content changes
            layer.compositingStrategy = if (state.covers) CompositingStrategy.Offscreen else CompositingStrategy.Auto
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

/**
 * A part of a page marked with [pageLeaf]: where it lies in the page with the parts that join it there, cut to the page,
 * the paper it is laid on and the sides of it that run on into the background beside them.
 */
internal class MarkedLeaf(val bounds: Rect, val paper: Brush?, private val seamless: PageLeafSides) {
    /** Whether the leaf runs on into the background along every side where [half] shows some, so it turns as all of it. */
    fun runsOnAcross(half: Rect): Boolean =
        (seamless.left || bounds.left <= half.left + FILLED_SIDE_SLACK) &&
            (seamless.top || bounds.top <= half.top + FILLED_SIDE_SLACK) &&
            (seamless.right || bounds.right >= half.right - FILLED_SIDE_SLACK) &&
            (seamless.bottom || bounds.bottom >= half.bottom - FILLED_SIDE_SLACK)
}

// A picture fitted to its page is laid out in whole pixels, so it can fall short of a side it fills by up to one
private const val FILLED_SIDE_SLACK = 1f

private data class PageLeafElement(val joins: Boolean, val paper: Brush?, val seamless: PageLeafSides) :
    ModifierNodeElement<PageLeafNode>() {
    override fun create() = PageLeafNode(joins, paper, seamless)

    override fun update(node: PageLeafNode) {
        node.joins = joins
        node.paper = paper
        node.seamless = seamless
    }
}

internal class PageLeafNode(var joins: Boolean, var paper: Brush?, var seamless: PageLeafSides) :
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

private fun Rect.including(other: Rect) =
    Rect(minOf(left, other.left), minOf(top, other.top), maxOf(right, other.right), maxOf(bottom, other.bottom))
