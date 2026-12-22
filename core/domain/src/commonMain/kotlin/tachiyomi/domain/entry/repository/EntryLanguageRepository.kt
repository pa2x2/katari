package tachiyomi.domain.entry.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.EntryLanguage

/** The languages entries' chapters are in, and which of them the person chose to see or to hide for an entry. */
interface EntryLanguageRepository {

    /** The languages of [entryIds]' chapters by entry; an entry whose chapters state none has no key. */
    fun subscribeByEntryIds(entryIds: Collection<Long>): Flow<Map<Long, List<EntryLanguage>>>

    /** See [subscribeByEntryIds]. */
    suspend fun getByEntryIds(entryIds: Collection<Long>): Map<Long, List<EntryLanguage>>

    /** Those of [entryIds] whose series, every title of it when merged, shows chapters in more than one language. */
    fun subscribeEntryIdsShowingSeveral(entryIds: Collection<Long>): Flow<Set<Long>>

    /** What the person chose for [entryIds], by entry, then by language: whether it is hidden. */
    suspend fun getChoices(entryIds: Collection<Long>): Map<Long, Map<String, Boolean>>

    /** Keeps whether each language of [hiddenByLanguage] is hidden for all of [entryIds], and their other choices. */
    suspend fun setChoices(entryIds: Collection<Long>, hiddenByLanguage: Map<String, Boolean>)

    /** Has [entryIds] follow the languages the person uses sources in again. */
    suspend fun clearChoices(entryIds: Collection<Long>)
}
