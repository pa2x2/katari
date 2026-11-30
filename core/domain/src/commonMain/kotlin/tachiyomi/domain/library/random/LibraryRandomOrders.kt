package tachiyomi.domain.library.random

import kotlinx.serialization.Serializable
import tachiyomi.domain.category.model.Category

/** An order a random sort shows: [seed] ranks the entries, [drawnAt] (epoch milliseconds) is when it was drawn. */
@Serializable
data class LibraryRandomOrder(val seed: Int, val drawnAt: Long)

/** This device's random orders, by [scope][libraryRandomOrderScope]. */
@Serializable
data class LibraryRandomOrders(val byScope: Map<Long, LibraryRandomOrder> = emptyMap()) {
    fun of(scope: Long): LibraryRandomOrder = byScope[scope] ?: LibraryRandomOrder(seed = 0, drawnAt = 0)
}

/**
 * Whose order a random sort of [category] shows: the category's own while categories are sorted separately, else the
 * one the whole library shares.
 */
fun libraryRandomOrderScope(category: Category?, sortsSeparately: Boolean): Long =
    category?.takeIf { sortsSeparately && !it.isSystemCategory }?.id ?: LIBRARY_WIDE_RANDOM_ORDER

const val LIBRARY_WIDE_RANDOM_ORDER = -1L
