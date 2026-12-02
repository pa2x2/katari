package eu.kanade.domain.source.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.language.SourceLanguages
import eu.kanade.domain.source.language.sourceLanguageKey
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import tachiyomi.domain.source.model.Source
import tachiyomi.domain.source.repository.SourceRepository
import java.util.SortedMap

@Inject
class GetLanguagesWithCatalogSources(
    private val repository: SourceRepository,
    private val preferences: SourcePreferences,
) {

    fun subscribe(): Flow<SortedMap<String, List<Source>>> {
        return combine(
            preferences.enabledLanguages.changes(),
            preferences.disabledSources.changes(),
            repository.getSources(),
        ) { enabledLanguages, disabledSources, sources ->
            val sortedSources = sources.filter { it.catalogue != null }.sortedWith(
                compareBy<Source> { it.id.toString() in disabledSources }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
            )

            sortedSources
                .groupBy { sourceLanguageKey(it.lang) }
                .toSortedMap(
                    compareBy<String> { it !in SourceLanguages(enabledLanguages) }.then(LocaleHelper.comparator),
                )
        }
    }
}
