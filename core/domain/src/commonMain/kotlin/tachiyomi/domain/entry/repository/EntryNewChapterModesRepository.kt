package tachiyomi.domain.entry.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.library.model.EntryRuleMode

/**
 * Stores what each entry chose for its new chapters, by action: whether they are downloaded (`download`) or worked on
 * by a kind of chapter work (the kind's id). An action an entry has no row for follows the library's rule.
 */
interface EntryNewChapterModesRepository {

    /** The entry's own choices by action; one missing follows the library's rule. */
    suspend fun getByEntryId(entryId: Long): Map<String, EntryRuleMode>

    fun subscribeByEntryId(entryId: Long): Flow<Map<String, EntryRuleMode>>

    /** The own choices of the entries in the profile's library, by entry id, then by action. */
    fun subscribeLibraryByProfile(profileId: Long): Flow<Map<Long, Map<String, EntryRuleMode>>>

    suspend fun set(entryIds: Collection<Long>, action: String, mode: EntryRuleMode)
}
