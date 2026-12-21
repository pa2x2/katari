package app.katari.entry.viewer.settings.tools

/** Where a viewer shows one of its tools. */
enum class ViewerToolPlace {
    TopBar,
    BottomRow,
    Menu,
    NotShown,
}

/**
 * Where a viewer shows each of its tools, in order within each place, and whether its bottom row names them. A layout
 * holds every tool of its viewer once, including the ones a device or a mode lacks, which the viewer skips where it
 * shows them, so a layout arranged on one device keeps its order on another.
 */
data class ViewerToolLayout<T : Any>(
    val topBar: List<T>,
    val bottomRow: List<T>,
    val menu: List<T>,
    val notShown: List<T>,
    val showsNames: Boolean = false,
) {
    fun tools(place: ViewerToolPlace): List<T> = when (place) {
        ViewerToolPlace.TopBar -> topBar
        ViewerToolPlace.BottomRow -> bottomRow
        ViewerToolPlace.Menu -> menu
        ViewerToolPlace.NotShown -> notShown
    }

    fun placeOf(tool: T): ViewerToolPlace? = ViewerToolPlace.entries.firstOrNull { tool in tools(it) }
}

sealed interface ViewerToolMove<T : Any> {
    data class Moved<T : Any>(val layout: ViewerToolLayout<T>) : ViewerToolMove<T>

    /** The tool is one that always stays in a bar, such as Settings, and was dropped in the menu or Not shown. */
    class StaysInBar<T : Any> : ViewerToolMove<T>
}

/**
 * Moves [tool] to [index] of [place], counted among the place's tools before the move. A tool of [barOnly] stays in a
 * bar: the viewer's settings panel is the way into everything else, arranging included.
 */
fun <T : Any> ViewerToolLayout<T>.move(
    tool: T,
    place: ViewerToolPlace,
    index: Int,
    barOnly: Set<T>,
): ViewerToolMove<T> {
    if (tool in barOnly && !place.isBar) return ViewerToolMove.StaysInBar()
    val from = placeOf(tool)
    val fromIndex = from?.let { tools(it).indexOf(tool) } ?: -1
    // Moving later within the same place, the tool's own slot before the target closes up first
    val target = if (from == place && fromIndex < index) index - 1 else index
    fun List<T>.without() = filterNot { it == tool }
    fun List<T>.withTool(at: ViewerToolPlace) =
        if (at == place) without().toMutableList().apply { add(target.coerceIn(0, size), tool) } else without()
    return ViewerToolMove.Moved(
        copy(
            topBar = topBar.withTool(ViewerToolPlace.TopBar),
            bottomRow = bottomRow.withTool(ViewerToolPlace.BottomRow),
            menu = menu.withTool(ViewerToolPlace.Menu),
            notShown = notShown.withTool(ViewerToolPlace.NotShown),
        ),
    )
}

val ViewerToolPlace.isBar: Boolean
    get() = this == ViewerToolPlace.TopBar || this == ViewerToolPlace.BottomRow
