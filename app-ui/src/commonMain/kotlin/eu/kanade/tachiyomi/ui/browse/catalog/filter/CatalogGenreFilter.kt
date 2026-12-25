package eu.kanade.tachiyomi.ui.browse.catalog

import eu.kanade.tachiyomi.source.entry.EntryFilter
import eu.kanade.tachiyomi.source.entry.EntryFilterList

/** Picks the genre called [name] in these filters; false when they have none of that name. */
internal fun EntryFilterList.selectGenre(name: String): Boolean {
    for (filter in this) {
        when (filter) {
            is EntryFilter.Group<*> -> {
                val genre = filter.state.firstOrNull { it is EntryFilter<*> && it.name.equals(name, true) } ?: continue
                when (genre) {
                    is EntryFilter.TriState -> genre.state = EntryFilter.TriState.STATE_INCLUDE
                    is EntryFilter.CheckBox -> genre.state = true
                }
                return true
            }
            is EntryFilter.Select<*> -> {
                val index = filter.values.indexOfFirst { it is String && it.equals(name, true) }
                if (index == -1) continue
                filter.state = index
                return true
            }
            else -> Unit
        }
    }
    return false
}
