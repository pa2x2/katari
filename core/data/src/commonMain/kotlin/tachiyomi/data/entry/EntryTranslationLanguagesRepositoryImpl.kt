package tachiyomi.data.entry

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.query.chunkedForSqlQuery
import tachiyomi.domain.entry.model.EntryTranslationLanguages
import tachiyomi.domain.entry.repository.EntryTranslationLanguagesRepository

@Inject
@SingleIn(AppScope::class)
class EntryTranslationLanguagesRepositoryImpl(
    private val handler: DatabaseHandler,
) : EntryTranslationLanguagesRepository {

    override suspend fun getByEntryId(entryId: Long): EntryTranslationLanguages? {
        return handler.awaitOneOrNull {
            entry_translation_languagesQueries.getByEntryId(entryId, ::mapLanguages)
        }
    }

    override suspend fun getByEntryIds(entryIds: Collection<Long>): Map<Long, EntryTranslationLanguages> {
        return entryIds.distinct().chunkedForSqlQuery().flatMap { chunk ->
            handler.awaitList { entry_translation_languagesQueries.getByEntryIds(chunk, ::mapLanguages) }
        }
            .associateBy(EntryTranslationLanguages::entryId)
    }

    override fun subscribeByEntryId(entryId: Long): Flow<EntryTranslationLanguages?> {
        return handler.subscribeToOneOrNull {
            entry_translation_languagesQueries.getByEntryId(entryId, ::mapLanguages)
        }
    }

    override fun subscribeByProfile(profileId: Long): Flow<List<EntryTranslationLanguages>> {
        return handler.subscribeToList {
            entry_translation_languagesQueries.getByProfile(profileId, ::mapLanguages)
        }
    }

    override suspend fun upsert(languages: EntryTranslationLanguages) {
        require(languages.contentLanguage != null || languages.targetLanguage != null) {
            "Entry translation languages must choose a language"
        }
        handler.await {
            entry_translation_languagesQueries.upsert(
                entryId = languages.entryId,
                contentLanguage = languages.contentLanguage,
                targetLanguage = languages.targetLanguage,
                updatedAt = languages.updatedAt,
            )
        }
    }

    override suspend fun setContentLanguage(entryId: Long, language: String?, updatedAt: Long) {
        handler.await(inTransaction = true) {
            if (language != null) {
                entry_translation_languagesQueries.upsertContentLanguage(
                    entryId = entryId,
                    language = language,
                    updatedAt = updatedAt,
                )
            } else {
                entry_translation_languagesQueries.deleteIfOnlyContentLanguage(entryId)
                entry_translation_languagesQueries.clearContentLanguage(updatedAt = updatedAt, entryId = entryId)
            }
        }
    }

    override suspend fun setTargetLanguage(entryId: Long, language: String?, updatedAt: Long) {
        handler.await(inTransaction = true) {
            if (language != null) {
                entry_translation_languagesQueries.upsertTargetLanguage(
                    entryId = entryId,
                    language = language,
                    updatedAt = updatedAt,
                )
            } else {
                entry_translation_languagesQueries.deleteIfOnlyTargetLanguage(entryId)
                entry_translation_languagesQueries.clearTargetLanguage(updatedAt = updatedAt, entryId = entryId)
            }
        }
    }

    override suspend fun clearLanguages(entryId: Long) {
        handler.await { entry_translation_languagesQueries.deleteLanguages(entryId) }
    }

    override suspend fun clearLanguagesByProfile(profileId: Long) {
        handler.await { entry_translation_languagesQueries.deleteLanguagesByProfile(profileId) }
    }

    private fun mapLanguages(
        entryId: Long,
        contentLanguage: String?,
        targetLanguage: String?,
        updatedAt: Long,
    ) = EntryTranslationLanguages(
        entryId = entryId,
        contentLanguage = contentLanguage,
        targetLanguage = targetLanguage,
        updatedAt = updatedAt,
    )
}
