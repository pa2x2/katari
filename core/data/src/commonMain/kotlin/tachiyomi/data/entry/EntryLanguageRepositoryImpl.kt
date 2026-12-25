package tachiyomi.data.entry

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.query.chunkedForSqlQuery
import tachiyomi.domain.entry.model.EntryLanguage
import tachiyomi.domain.entry.repository.EntryLanguageRepository

@Inject
@SingleIn(AppScope::class)
class EntryLanguageRepositoryImpl(
    private val handler: DatabaseHandler,
) : EntryLanguageRepository {

    override fun subscribeByEntryIds(entryIds: Collection<Long>): Flow<Map<Long, List<EntryLanguage>>> {
        if (entryIds.isEmpty()) return flowOf(emptyMap())
        val chunks = entryIds.distinct().chunkedForSqlQuery().map { chunk ->
            handler.subscribeToList { hidden_entry_languagesQueries.getLanguagesByEntryIds(chunk, ::mapLanguage) }
        }
        return combine(chunks) { rows -> rows.toList().flatten().byEntry() }.distinctUntilChanged()
    }

    override suspend fun getByEntryIds(entryIds: Collection<Long>): Map<Long, List<EntryLanguage>> =
        entryIds.distinct().chunkedForSqlQuery()
            .flatMap { chunk ->
                handler.awaitList { hidden_entry_languagesQueries.getLanguagesByEntryIds(chunk, ::mapLanguage) }
            }
            .byEntry()

    override fun subscribeEntryIdsShowingSeveral(entryIds: Collection<Long>): Flow<Set<Long>> {
        if (entryIds.isEmpty()) return flowOf(emptySet())
        val chunks = entryIds.distinct().chunkedForSqlQuery().map { chunk ->
            handler.subscribeToList { hidden_entry_languagesQueries.getEntryIdsShowingSeveral(chunk) }
        }
        return combine(chunks) { ids -> ids.flatMapTo(hashSetOf()) { it }.toSet() }.distinctUntilChanged()
    }

    override suspend fun getChoices(entryIds: Collection<Long>): Map<Long, Map<String, Boolean>> =
        entryIds.distinct().chunkedForSqlQuery()
            .flatMap { chunk -> handler.awaitList { entry_language_choicesQueries.getByEntryIds(chunk) } }
            .groupBy({ it.entry_id }, { it.language to it.hidden })
            .mapValues { (_, choices) -> choices.toMap() }

    override suspend fun setChoices(entryIds: Collection<Long>, hiddenByLanguage: Map<String, Boolean>) {
        handler.await(inTransaction = true) {
            entryIds.distinct().forEach { entryId ->
                hiddenByLanguage.forEach { (language, hidden) ->
                    entry_language_choicesQueries.upsert(entryId, language, hidden)
                }
            }
        }
    }

    override suspend fun clearChoices(entryIds: Collection<Long>) {
        handler.await(inTransaction = true) {
            entryIds.distinct().forEach { entry_language_choicesQueries.deleteByEntryId(it) }
        }
    }

    private fun mapLanguage(
        entryId: Long,
        language: String,
        chapterCount: Long,
        hidden: Long,
        turnedOn: Long,
    ): Pair<Long, EntryLanguage> = entryId to EntryLanguage(
        language = language,
        chapterCount = chapterCount.toInt(),
        hidden = hidden != 0L,
        turnedOn = turnedOn != 0L,
    )

    private fun List<Pair<Long, EntryLanguage>>.byEntry(): Map<Long, List<EntryLanguage>> =
        groupBy({ it.first }, { it.second })
}
