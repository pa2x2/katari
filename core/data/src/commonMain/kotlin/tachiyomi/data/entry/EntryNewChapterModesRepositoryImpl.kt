package tachiyomi.data.entry

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.library.toColumn
import tachiyomi.data.library.toEntryRuleMode
import tachiyomi.domain.entry.repository.EntryNewChapterModesRepository
import tachiyomi.domain.library.model.EntryRuleMode

@Inject
@SingleIn(AppScope::class)
class EntryNewChapterModesRepositoryImpl(
    private val handler: DatabaseHandler,
) : EntryNewChapterModesRepository {

    override suspend fun getByEntryId(entryId: Long): Map<String, EntryRuleMode> {
        return handler.awaitList { entry_new_chapter_modesQueries.getByEntryId(entryId, ::actionMode) }.toMap()
    }

    override fun subscribeByEntryId(entryId: Long): Flow<Map<String, EntryRuleMode>> {
        return handler.subscribeToList { entry_new_chapter_modesQueries.getByEntryId(entryId, ::actionMode) }
            .map { it.toMap() }
    }

    override fun subscribeLibraryByProfile(profileId: Long): Flow<Map<Long, Map<String, EntryRuleMode>>> {
        return handler.subscribeToList {
            entry_new_chapter_modesQueries.getLibraryByProfile(profileId, ::entryActionMode)
        }
            .map { it.byEntry() }
    }

    override suspend fun set(entryIds: Collection<Long>, action: String, mode: EntryRuleMode) {
        handler.await(inTransaction = true) {
            entryIds.forEach { entryId ->
                when (mode) {
                    EntryRuleMode.FOLLOW_RULES -> entry_new_chapter_modesQueries.delete(entryId, action)
                    EntryRuleMode.ALWAYS, EntryRuleMode.NEVER ->
                        entry_new_chapter_modesQueries.upsert(entryId, action, mode.toColumn())
                }
            }
        }
    }

    private fun actionMode(action: String, mode: String) = action to mode.toEntryRuleMode()

    private fun entryActionMode(entryId: Long, action: String, mode: String) =
        Triple(entryId, action, mode.toEntryRuleMode())

    private fun List<Triple<Long, String, EntryRuleMode>>.byEntry() =
        groupBy({ it.first }, { it.second to it.third }).mapValues { (_, modes) -> modes.toMap() }
}
