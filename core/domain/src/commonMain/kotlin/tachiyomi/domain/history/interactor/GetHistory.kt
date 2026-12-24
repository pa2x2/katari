package tachiyomi.domain.history.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import tachiyomi.domain.history.model.History
import tachiyomi.domain.history.model.HistoryFeed
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.source.service.HiddenSourceIds

@Inject
class GetHistory(
    private val repository: HistoryRepository,
    private val hiddenSourceIds: HiddenSourceIds,
) {

    suspend fun await(entryId: Long): List<History> {
        return repository.getHistoryByEntryId(entryId)
    }

    fun subscribe(query: String, profileId: Long): Flow<HistoryFeed> {
        return combine(
            repository.getHistory(query, profileId),
            hiddenSourceIds.subscribe(profileId),
        ) { history, hiddenSources ->
            val (fromHiddenSources, visible) = history.partition { it.coverData.sourceId in hiddenSources }
            HistoryFeed(rows = visible, fromHiddenSources = fromHiddenSources.map { it.entryId })
        }
    }
}
