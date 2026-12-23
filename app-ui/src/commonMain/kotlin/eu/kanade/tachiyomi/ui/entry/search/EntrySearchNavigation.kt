package eu.kanade.tachiyomi.ui.entry.search

import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.domain.source.model.CATALOGUE_POPULAR_QUERY
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen

/**
 * The searches an entry's page starts. A title found in a source leads to more of that source, on top of the page so
 * that going back returns to it. One of the person's own leads to their library, whose search is a home tab, so the
 * page closes.
 *
 * @param catalogueSourceId the source the entry was found in; null for one opened from the library or anywhere else that
 *   lists the person's own titles, and for a source without a catalogue.
 */
internal class EntrySearchNavigation(
    private val navigator: Navigator,
    private val catalogueSourceId: Long?,
) {
    /** Narrowed to [entryType], the type of the entry the search starts from. */
    fun searchEverySource(query: String, entryType: EntryType) {
        navigator.push(GlobalSearchScreen(query, entryType = entryType))
    }

    /** Looks for other titles with [term], a genre or another fact about the entry. */
    suspend fun searchWhereFound(term: String) {
        if (catalogueSourceId != null) {
            navigator.push(CatalogScreen(catalogueSourceId, listingQuery = null, genre = term))
        } else {
            searchLibrary(term)
        }
    }

    /** Shows what else the entry's source has; [librarySearchQuery] finds its titles in the library. */
    suspend fun showSourceTitles(librarySearchQuery: String) {
        if (catalogueSourceId != null) {
            navigator.push(CatalogScreen(catalogueSourceId, CATALOGUE_POPULAR_QUERY))
        } else {
            searchLibrary(librarySearchQuery)
        }
    }

    private suspend fun searchLibrary(query: String) {
        // The home screen is in the outermost navigator; a page opened from Settings has one of its own
        generateSequence(navigator) { it.parent }.last().popUntilRoot()
        HomeScreen.searchLibrary(query)
    }
}
