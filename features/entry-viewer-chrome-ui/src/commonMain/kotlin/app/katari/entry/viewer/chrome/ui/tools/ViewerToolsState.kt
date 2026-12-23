package app.katari.entry.viewer.chrome.ui.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import app.katari.entry.viewer.settings.tools.ViewerToolCatalogue
import app.katari.entry.viewer.settings.tools.ViewerToolLayout
import app.katari.entry.viewer.settings.tools.ViewerToolMove
import app.katari.entry.viewer.settings.tools.ViewerToolPlace
import app.katari.entry.viewer.settings.tools.ViewerToolRowFit
import app.katari.entry.viewer.settings.tools.fitBottomRow
import app.katari.entry.viewer.settings.tools.move
import app.katari.presentation.kit.control.DropEdge

/**
 * A viewer's tool layout and its arranging. Outside arranging, the bars show the saved layout, and the bottom row's
 * room ([rowSlots]) decides which of its tools the menu shows instead. Arranging works on a draft that Done saves and
 * leaving or Back drops; while it runs, a drag carries one tool over the bars and the arranging panel.
 */
@Stable
class ViewerToolsState<T : Enum<T>> internal constructor(
    private val catalogue: ViewerToolCatalogue<T>,
    saved: ViewerToolLayout<T>,
) {
    internal var saved by mutableStateOf(saved)
    internal var onSave: (ViewerToolLayout<T>) -> Unit = {}

    var draft by mutableStateOf<ViewerToolLayout<T>?>(null)
        private set

    val arranging: Boolean get() = draft != null

    /** The layout the bars show: the draft while arranging. */
    val layout: ViewerToolLayout<T> get() = draft ?: saved

    /**
     * How many tools the bottom row has room for, which the row sets each time it is laid out; null until then, which
     * shows them all.
     */
    var rowSlots by mutableStateOf<Int?>(null)

    /** Whether the top bar's menu is open, which a viewer whose controls hide by themselves waits for. */
    var menuOpen by mutableStateOf(false)
        internal set

    internal var dragged by mutableStateOf<ViewerToolItem<T>?>(null)
    internal var pointer by mutableStateOf(Offset.Unspecified)
    internal var target by mutableStateOf<ViewerToolDropTarget?>(null)
    internal val toolBounds = mutableStateMapOf<T, Rect>()
    internal val placeBounds = mutableStateMapOf<ViewerToolPlace, Rect>()

    /** Set when a drop of Settings out of the bars was refused, until the next drag. */
    internal var refusedBarOnly by mutableStateOf(false)

    fun startArranging() {
        draft = saved
    }

    fun cancelArranging() {
        draft = null
        endDrag()
        refusedBarOnly = false
        toolBounds.clear()
        placeBounds.clear()
    }

    fun finishArranging() {
        draft?.let {
            saved = it
            onSave(it)
        }
        cancelArranging()
    }

    fun resetArranging() {
        draft = catalogue.default
    }

    fun setShowsNames(showsNames: Boolean) {
        draft = draft?.copy(showsNames = showsNames)
    }

    /**
     * The tools of [items] that [place] shows: while arranging, every one this device has, so it can be put elsewhere;
     * otherwise those that apply now.
     */
    internal fun shown(place: ViewerToolPlace, items: Map<T, ViewerToolItem<T>>): List<ViewerToolItem<T>> =
        layout.tools(place).mapNotNull { items[it] }.filter { arranging || it.available }

    /** The bottom row's tools that apply now, split by the row's room. */
    internal fun rowFit(items: Map<T, ViewerToolItem<T>>): ViewerToolRowFit<T> {
        val available = layout.bottomRow.filter { items[it]?.available == true }
        return fitBottomRow(available, rowSlots ?: available.size, catalogue.barOnly)
    }

    /**
     * What the bottom row draws of [items]: outside arranging, the tools that apply now and that its room holds; while
     * arranging, every one, with those past its room dimmed.
     */
    fun rowTools(items: List<ViewerToolItem<T>>): ViewerToolRowTools<T> {
        val byTool = items.associateBy { it.tool }
        val fit = rowFit(byTool)
        return if (arranging) {
            ViewerToolRowTools(shown(ViewerToolPlace.BottomRow, byTool), fit.inMenu.toSet())
        } else {
            ViewerToolRowTools(fit.shown.mapNotNull { byTool[it] }, emptySet())
        }
    }

    /** What the top bar's menu lists outside arranging: the row's tools without room, then the menu's own. */
    internal fun menuItems(items: Map<T, ViewerToolItem<T>>): List<ViewerToolItem<T>> =
        rowFit(items).inMenu.mapNotNull { items[it] } + shown(ViewerToolPlace.Menu, items)

    /**
     * Where a drop would put the dragged tool against [tool], one of [shown] in [place]: before the first shown tool at
     * or past the drop's index, or after the last when there is none.
     */
    internal fun dropEdge(place: ViewerToolPlace, tool: T, shown: List<T>): DropEdge? {
        val to = target?.takeIf { it.place == place && dragged != null } ?: return null
        val all = layout.tools(place)
        val next = shown.firstOrNull { all.indexOf(it) >= to.index }
        return when {
            next == tool -> DropEdge.Start
            next == null && tool == shown.lastOrNull() -> DropEdge.End
            else -> null
        }
    }

    internal fun startDrag(item: ViewerToolItem<T>, at: Offset) {
        refusedBarOnly = false
        dragged = item
        drag(at)
    }

    internal fun drag(at: Offset) {
        pointer = at
        target = dropTargetAt(at)
    }

    internal fun drop() {
        val tool = dragged?.tool
        val to = target
        endDrag()
        val current = draft ?: return
        if (tool == null || to == null) return
        when (val moved = current.move(tool, to.place, to.index, catalogue.barOnly)) {
            is ViewerToolMove.Moved -> draft = moved.layout
            is ViewerToolMove.StaysInBar -> refusedBarOnly = true
        }
    }

    internal fun endDrag() {
        dragged = null
        pointer = Offset.Unspecified
        target = null
    }

    /** Whether dropping the dragged tool where the pointer is would be refused. */
    internal val dropRefused: Boolean
        get() {
            val tool = dragged?.tool ?: return false
            val place = target?.place ?: return false
            return tool in catalogue.barOnly && (place == ViewerToolPlace.Menu || place == ViewerToolPlace.NotShown)
        }

    private fun dropTargetAt(at: Offset): ViewerToolDropTarget? {
        val place = placeBounds.entries.firstOrNull { it.value.contains(at) }?.key ?: return null
        val tools = layout.tools(place).filter { it in toolBounds }
        // Bars run along a line; the panel's places wrap, so a tool's row counts before its place along it
        val index = tools.indexOfFirst { tool ->
            val bounds = toolBounds.getValue(tool)
            when (place) {
                ViewerToolPlace.TopBar, ViewerToolPlace.BottomRow -> at.x < bounds.center.x
                ViewerToolPlace.Menu, ViewerToolPlace.NotShown ->
                    at.y < bounds.top || (at.y < bounds.bottom && at.x < bounds.center.x)
            }
        }.let { if (it == -1) layout.tools(place).size else layout.tools(place).indexOf(tools[it]) }
        return ViewerToolDropTarget(place, index)
    }
}

internal data class ViewerToolDropTarget(val place: ViewerToolPlace, val index: Int)

/** The tools a bottom row draws, in order, and those of them it has no room for, which it dims. */
class ViewerToolRowTools<T : Any>(val shown: List<ViewerToolItem<T>>, val dimmed: Set<T>)

/** The tool layout [saved] for a viewer, which Done in arranging passes to [onSave]. */
@Composable
fun <T : Enum<T>> rememberViewerToolsState(
    catalogue: ViewerToolCatalogue<T>,
    saved: ViewerToolLayout<T>,
    onSave: (ViewerToolLayout<T>) -> Unit,
): ViewerToolsState<T> {
    val state = remember(catalogue) { ViewerToolsState(catalogue, saved) }
    val currentOnSave by rememberUpdatedState(onSave)
    SideEffect {
        state.saved = saved
        state.onSave = { currentOnSave(it) }
    }
    return state
}
