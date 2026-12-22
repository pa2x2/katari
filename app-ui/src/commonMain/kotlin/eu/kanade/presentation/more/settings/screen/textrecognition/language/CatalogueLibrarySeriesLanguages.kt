package eu.kanade.presentation.more.settings.screen.textrecognition.language

import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.language.api.tag.LanguageTag
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.language.contentLanguage
import kotlinx.coroutines.flow.first
import tachiyomi.domain.entry.repository.EntryRepository

/** Reads each series' language, its own or else the one the catalogue describes its source with. */
@Inject
@ContributesBinding(AppScope::class)
class CatalogueLibrarySeriesLanguages(
    private val entryRepository: EntryRepository,
    private val catalogue: EntryCatalogueFeature,
) : LibrarySeriesLanguages {
    override suspend fun languages(): List<LanguageTag> {
        catalogue.isInitialized.first { it }
        return entryRepository.getLibraryEntries().mapNotNull { entry ->
            contentLanguage(entry, chapterLanguage = null, catalogue.description(entry.source).language)
                ?.let(LanguageTag::parse)
        }
    }
}
