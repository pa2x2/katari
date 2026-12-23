package tachiyomi.domain.history.interactor

import dev.zacsweers.metro.Inject
import tachiyomi.domain.history.repository.HistoryRepository

@Inject
class RemoveHistory(
    private val repository: HistoryRepository,
) {

    suspend fun awaitAll(clearStatistics: Boolean): Boolean {
        return repository.clearHistory(clearStatistics)
    }

    suspend fun await(entryId: Long) {
        repository.resetHistoryByEntryId(entryId)
    }
}
