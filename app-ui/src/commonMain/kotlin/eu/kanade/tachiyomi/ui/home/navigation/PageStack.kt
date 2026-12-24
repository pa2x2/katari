package eu.kanade.tachiyomi.ui.home.navigation

/**
 * This stack of screens once the sidebar has opened a [page] over it. [isPage] tells the sidebar's pages from screens
 * opened from them, such as a series; the stack's first screen is a page.
 *
 * The page goes over the screen on top, so going back returns to that screen; a page on top makes way for it, so
 * clicking through several still returns there. Only the page that screen was opened from is gone back to instead.
 * Where the page was open further down it is dropped with what was opened from it, so going between pages and series
 * all day doesn't grow the stack.
 */
internal fun <T> List<T>.withPageOnTop(page: () -> T, isOpened: (T) -> Boolean, isPage: (T) -> Boolean): List<T> {
    val starts = indices.filter { it == 0 || isPage(this[it]) }
    val visits = starts.mapIndexed { index, start -> subList(start, starts.getOrElse(index + 1) { size }) }
    if (isOpened(visits.last().first())) return take(starts.last() + 1)

    val remaining = if (visits.size > 1 && visits.last().size == 1) visits.dropLast(1) else visits
    val covered = remaining.last()
    val below = remaining.dropLast(1)
    if (covered.size == 1 && isOpened(covered.first())) return below.flatten() + covered

    return below.flatMapIndexed { index, visit ->
        when {
            !isOpened(visit.first()) -> visit
            index == 0 -> visit.take(1)
            else -> emptyList()
        }
    } + covered + page()
}
