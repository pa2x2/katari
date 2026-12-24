package eu.kanade.domain.source.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.language.sourceLanguageKey
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.domain.source.model.Source
import tachiyomi.domain.source.repository.SourceRepository
import java.util.SortedMap

@Inject
class GetLanguagesWithCatalogSources(
    private val repository: SourceRepository,
) {

    fun subscribe(): Flow<SortedMap<String, List<Source>>> {
        return repository.getSources().map { sources ->
            sources.filter { it.catalogue != null }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                .groupBy { sourceLanguageKey(it.lang) }
                .toSortedMap(LocaleHelper.comparator)
        }
    }
}
