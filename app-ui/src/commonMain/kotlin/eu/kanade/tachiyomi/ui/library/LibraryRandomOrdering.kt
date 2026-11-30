package eu.kanade.tachiyomi.ui.library

import tachiyomi.domain.library.model.LibraryItemKey
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.model.effectiveLibrarySort
import tachiyomi.domain.library.random.LIBRARY_WIDE_RANDOM_ORDER
import tachiyomi.domain.library.random.LibraryRandomOrders
import tachiyomi.domain.library.random.LibraryShuffles
import tachiyomi.domain.library.random.ShownRandomOrder
import tachiyomi.domain.library.random.libraryRandomOrderScope

/**
 * What random sorts need besides the pages: this device's [orders], whether categories keep their own
 * ([sortsSeparately]), and when the library was last shown ([shownAt], epoch milliseconds; null until it first is).
 */
internal data class LibraryRandomSortState(
    val orders: LibraryRandomOrders,
    val sortsSeparately: Boolean,
    val shownAt: Long?,
)

/** The random orders [pages] show, each drawn again if its sort said so when the library was last shown. */
internal fun LibraryShuffles.ordersFor(
    pages: List<LibraryPage>,
    data: LibraryViewModel.LibraryData,
    globalSort: LibrarySort,
    state: LibraryRandomSortState,
): LibraryRandomOrders {
    val shownAt = state.shownAt ?: return state.orders
    val shown = pages
        .mapNotNull { page ->
            val sort = page.category.effectiveLibrarySort(globalSort)
            if (sort.type != LibrarySort.Type.Random) return@mapNotNull null
            libraryRandomOrderScope(page.category, state.sortsSeparately) to sort.reshuffle
        }
        .distinctBy { (scope) -> scope }
        .map { (scope, reshuffle) ->
            val finishedReads = if (reshuffle == LibrarySort.Reshuffle.EntryRead) {
                data.finished
                    .filter { item -> scope == LIBRARY_WIDE_RANDOM_ORDER || scope in item.categories }
                    .mapNotNull { item -> item.lastRead }
            } else {
                emptyList()
            }
            ShownRandomOrder(scope, reshuffle, finishedReads)
        }
    return reshuffled(state.orders, shown, shownAt)
}

/**
 * Random sort ranks every entry by a hash of the seed and its key instead of shuffling the list. A seeded shuffle
 * only repeats for the same input, so an entry leaving the page (such as one a filter hides once it is read) would
 * reshuffle every other entry and throw off the scroll position.
 */
internal fun List<LibraryItemKey>.inRandomOrder(seed: Int): List<LibraryItemKey> {
    return sortedBy { key -> randomRank(seed, key) }
}

private fun randomRank(seed: Int, key: LibraryItemKey): Long {
    val identity = mix(key.id * GOLDEN_GAMMA + key.type.ordinal)
    return mix(identity xor seed.toLong())
}

// SplitMix64 finalizer: spreads neighbouring ids and seeds across the whole range.
private fun mix(value: Long): Long {
    var z = value
    z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
    z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
    return z xor (z ushr 31)
}

private const val GOLDEN_GAMMA = -0x61c8864680b583ebL
