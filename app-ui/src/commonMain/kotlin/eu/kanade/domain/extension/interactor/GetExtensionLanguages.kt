package eu.kanade.domain.extension.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.language.sourceLanguageKey
import eu.kanade.tachiyomi.extension.ExtensionManagement
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Inject
class GetExtensionLanguages(
    private val extensions: ExtensionManagement,
) {
    fun subscribe(): Flow<List<String>> {
        return extensions.available.map { availableExtensions ->
            availableExtensions
                .flatMap { ext ->
                    ext.sources.map { sourceLanguageKey(it.lang) }
                }
                .distinct()
                .sortedWith(LocaleHelper.comparator)
        }
    }
}
