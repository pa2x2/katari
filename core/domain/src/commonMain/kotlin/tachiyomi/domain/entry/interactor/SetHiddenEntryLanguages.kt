package tachiyomi.domain.entry.interactor

import dev.zacsweers.metro.Inject
import tachiyomi.domain.entry.model.EntryLanguages
import tachiyomi.domain.entry.repository.EntryLanguageRepository

/** Keeps which languages of a series' chapters the person hides, for all its titles when it is merged. */
@Inject
class SetHiddenEntryLanguages(
    private val repository: EntryLanguageRepository,
) {
    /**
     * Hides [hidden] and shows the series' other languages. Picking what would be hidden anyway drops the choice, so
     * the series follows the languages the person uses sources in again.
     */
    suspend fun await(entryIds: Collection<Long>, hidden: Set<String>) {
        val languages = EntryLanguages(repository.getByEntryIds(entryIds))
        if (hidden == languages.hiddenByDefault) {
            repository.clearChoices(entryIds)
        } else {
            repository.setChoices(entryIds, languages.languages.associate { it.language to (it.language in hidden) })
        }
    }

    /** Drops the choice, so the series follows the languages the person uses sources in again. */
    suspend fun reset(entryIds: Collection<Long>) {
        repository.clearChoices(entryIds)
    }
}
