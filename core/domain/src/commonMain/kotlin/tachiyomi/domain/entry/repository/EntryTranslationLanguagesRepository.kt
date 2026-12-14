package tachiyomi.domain.entry.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.EntryTranslationLanguages

/** Stores translation languages per entry; an entry that chooses none has no record. */
interface EntryTranslationLanguagesRepository {

    suspend fun getByEntryId(entryId: Long): EntryTranslationLanguages?

    /** The records of those of [entryIds] that have one, by entry id. */
    suspend fun getByEntryIds(entryIds: Collection<Long>): Map<Long, EntryTranslationLanguages>

    fun subscribeByEntryId(entryId: Long): Flow<EntryTranslationLanguages?>

    /** Records of the profile's entries, ordered by entry title. */
    fun subscribeByProfile(profileId: Long): Flow<List<EntryTranslationLanguages>>

    /** Replaces the entry's record; [languages] must choose at least one language. */
    suspend fun upsert(languages: EntryTranslationLanguages)

    suspend fun setContentLanguage(entryId: Long, language: String?, updatedAt: Long)

    suspend fun setTargetLanguage(entryId: Long, language: String?, updatedAt: Long)

    /** Makes the entry follow the default languages again. */
    suspend fun clearLanguages(entryId: Long)

    /** [clearLanguages] for every entry of the profile. */
    suspend fun clearLanguagesByProfile(profileId: Long)
}
