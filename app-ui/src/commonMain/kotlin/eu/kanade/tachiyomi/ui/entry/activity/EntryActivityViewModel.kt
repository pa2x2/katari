package eu.kanade.tachiyomi.ui.entry.activity

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.entry.interactions.statistics.EntryStatisticsFeature
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.resubscribeOnFailure
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.statistics.entry.EntryActivityRepository
import tachiyomi.domain.statistics.entry.EntryActivitySummary
import tachiyomi.domain.statistics.entry.EntryCatchUpEstimate
import tachiyomi.domain.statistics.entry.EntryChapterDuration

/**
 * What the activity ledger knows about one title: totals for its activity line and sheet, the time each read chapter
 * took, and how long its unread chapters are estimated to take.
 *
 * @param memberIds the merged title's members, or the entry alone.
 */
@AssistedInject
class EntryActivityViewModel(
    @Assisted type: EntryType,
    @Assisted memberIds: List<Long>,
    repository: EntryActivityRepository,
    chapterTimes: EntryChapterTimes,
    statisticsFeature: EntryStatisticsFeature,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(type: EntryType, memberIds: List<Long>): EntryActivityViewModel
    }

    val state: StateFlow<EntryActivityViewModel.State>
        field = MutableStateFlow<EntryActivityViewModel.State>(State())

    /** The type's "Chapters read" wording; null when Statistics doesn't cover the type. */
    val consumedUnitLabel = statisticsFeature.contribution(type)?.consumedUnitLabel

    init {
        viewModelScope.launchIO {
            combine(
                repository.subscribeSummary(memberIds),
                chapterTimes.subscribe(type, memberIds),
            ) { summary, times ->
                State(
                    summary = summary.takeIf { it.totalDurationMillis > 0L },
                    readChapterDurations = times.spent
                        .filter(EntryChapterDuration::read)
                        .associate { it.chapterId to it.durationMillis },
                    catchUp = times.catchUp,
                )
            }
                .resubscribeOnFailure(this@EntryActivityViewModel)
                .collectLatest { state.value = it }
        }
    }

    @Immutable
    data class State(
        /** Null when nothing was ever recorded for the title. */
        val summary: EntryActivitySummary? = null,
        val readChapterDurations: Map<Long, Long> = emptyMap(),
        val catchUp: EntryCatchUpEstimate = EntryCatchUpEstimate.Unknown,
    )
}
