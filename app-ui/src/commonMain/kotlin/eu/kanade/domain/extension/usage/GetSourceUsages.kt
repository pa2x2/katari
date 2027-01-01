package eu.kanade.domain.extension.usage

import app.katari.profiles.core.ProfileManager
import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.model.SourceFeed
import eu.kanade.domain.source.service.ProfileSourcePreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.source.repository.SourceRepository

/** Reads what every profile has from each source, archived profiles included: theirs is back once they are. */
@Inject
class GetSourceUsages(
    private val sourceRepository: SourceRepository,
    private val historyRepository: HistoryRepository,
    private val profileManager: ProfileManager,
    private val profilePreferences: ProfileSourcePreferences,
) {
    fun subscribe(): Flow<SourceUsages> = combine(
        sourceRepository.getLibraryCountsBySource(),
        feedsByProfile(),
        historyRepository.getLastReadBySource(),
        ::SourceUsages,
    )
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun feedsByProfile(): Flow<Map<Long, List<SourceFeed>>> = profileManager.profiles
        // Empty only until the profiles are first read
        .filter { it.isNotEmpty() }
        .map { profiles -> profiles.map { it.id } }
        .distinctUntilChanged()
        .flatMapLatest { profileIds ->
            combine(
                profileIds.map { id -> profilePreferences.forProfile(id).savedFeeds.changes().map { id to it } },
            ) { it.toMap() }
        }
}
