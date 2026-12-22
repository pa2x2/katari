package app.katari.sourcemigration.list.search

import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueSearchRequest
import app.katari.entry.interactions.catalogue.EntryCatalogueSearchResult
import app.katari.entry.interactions.catalogue.EntryCatalogueSourceInfo
import tachiyomi.domain.entry.model.Entry

class SmartSourceSearchEngine(
    extraSearchParams: String?,
    private val catalogueFeature: EntryCatalogueFeature,
) : BaseSmartSearchEngine<Entry>(extraSearchParams) {

    override fun getTitle(result: Entry) = result.title

    /**
     * The entry of [source] closest to [entry] by its title, looked for with broader queries when [deep]. The entry's
     * other names are tried one after another only when the title finds nothing.
     */
    suspend fun search(source: EntryCatalogueSourceInfo, entry: Entry, deep: Boolean): Entry? {
        var failed = false
        val searchAction: SearchAction<Entry> = { query ->
            when (
                val result = catalogueFeature.search(
                    EntryCatalogueSearchRequest(source.id, query, requiredType = entry.type),
                )
            ) {
                is EntryCatalogueSearchResult.Success -> result.entries
                is EntryCatalogueSearchResult.Unavailable,
                is EntryCatalogueSearchResult.Failed,
                -> {
                    failed = true
                    emptyList()
                }
            }
        }

        val byTitle = if (deep) deepSearch(searchAction, entry.title) else regularSearch(searchAction, entry.title)
        if (byTitle != null) return byTitle
        for (name in entry.alternativeTitles) {
            // A source that doesn't answer isn't asked again for each name
            if (failed) return null
            regularSearch(searchAction, name)?.let { return it }
        }
        return null
    }
}
