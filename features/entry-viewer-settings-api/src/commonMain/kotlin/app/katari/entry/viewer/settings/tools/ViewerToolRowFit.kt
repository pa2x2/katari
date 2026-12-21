package app.katari.entry.viewer.settings.tools

/**
 * The bottom row's [tools] split by what the row has room for, [slots] tools: the ones it shows, and the ones the menu
 * shows instead. Tools leave from the row's end, skipping the [barOnly] ones, which always stay, so the order someone
 * arranged decides what a narrow window keeps.
 */
fun <T : Any> fitBottomRow(tools: List<T>, slots: Int, barOnly: Set<T>): ViewerToolRowFit<T> {
    val shown = tools.toMutableList()
    val moved = mutableListOf<T>()
    while (shown.size > slots.coerceAtLeast(0)) {
        val last = shown.indexOfLast { it !in barOnly }
        if (last == -1) break
        moved.add(0, shown.removeAt(last))
    }
    return ViewerToolRowFit(shown = shown, inMenu = moved)
}

data class ViewerToolRowFit<T : Any>(val shown: List<T>, val inMenu: List<T>)
