package eu.kanade.tachiyomi.ui.stats.recap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.entry.interactions.statistics.EntryStatisticsFeature
import app.katari.profiles.core.ProfileStore
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.tachiyomi.data.coil.ImageLoaderPlatform
import eu.kanade.tachiyomi.ui.stats.recap.cover.RecapCoverColors
import eu.kanade.tachiyomi.ui.stats.recap.cover.recapCoverColors
import eu.kanade.tachiyomi.ui.stats.recap.delivery.editionKey
import eu.kanade.tachiyomi.ui.stats.recap.delivery.newYearRecap
import eu.kanade.tachiyomi.ui.stats.recap.period.StatisticsRecapPeriod
import eu.kanade.tachiyomi.ui.stats.recap.period.previous
import eu.kanade.tachiyomi.ui.stats.recap.period.scope
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapPage
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapStory
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapTitle
import eu.kanade.tachiyomi.ui.stats.recap.story.buildStatisticsRecapStory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.source.service.NsfwSourceIds
import tachiyomi.domain.statistics.recap.StatisticsRecapActivity
import tachiyomi.domain.statistics.recap.StatisticsRecapPeriodTotals
import tachiyomi.domain.statistics.recap.StatisticsRecapRepository
import tachiyomi.domain.statistics.service.StatisticsPreferences
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds

/**
 * Loads a period's activity once, then rebuilds its story whenever titles are hidden or shown, so hiding a title
 * takes effect on the page being watched.
 */
@AssistedInject
class StatisticsRecapViewModel(
    @Assisted private val period: StatisticsRecapPeriod,
    private val imageLoaderPlatform: ImageLoaderPlatform,
    activeProfileProvider: ActiveProfileProvider,
    profileStore: ProfileStore,
    private val recapRepository: StatisticsRecapRepository,
    private val statisticsFeature: EntryStatisticsFeature,
    private val nsfwSourceIds: NsfwSourceIds,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(period: StatisticsRecapPeriod): StatisticsRecapViewModel
    }

    val state: StateFlow<StatisticsRecapViewModel.State>
        field = MutableStateFlow<StatisticsRecapViewModel.State>(State.Loading)

    private val profileId = activeProfileProvider.activeProfileId
    private val preferences = StatisticsPreferences(profileStore.profileStore(profileId))

    /** Hidden titles are kept per year, so a title hidden from a month stays hidden from that year's other recaps. */
    private val hiddenPrefix = "${period.end.year}:"

    /** The colours of the covers the story takes some from, by entry id; null where a cover couldn't be loaded. */
    val coverColors: StateFlow<Map<Long, RecapCoverColors?>>
        field = MutableStateFlow<Map<Long, RecapCoverColors?>>(emptyMap())

    private val coverColorLoads = mutableMapOf<Long, Job>()
    private val coverColorSlots = Semaphore(COLOR_LOADS_AT_ONCE)

    init {
        if (period is StatisticsRecapPeriod.Year && period.editionKey == newYearRecap(LocalDate.now())?.editionKey) {
            viewModelScope.launchIO { recapRepository.setOpenedYearRecap(profileId, period.editionKey) }
        }
        viewModelScope.launchIO {
            val loaded = try {
                load()
            } catch (error: Exception) {
                logcat(LogPriority.ERROR, error)
                null
            }
            when {
                loaded == null -> state.update { State.Failed }
                loaded.first.segments.isEmpty() -> state.update { State.Empty }
                else -> collectStories(loaded.first, loaded.second)
            }
        }
    }

    private suspend fun load() = withIOContext {
        val activity = period.scope(
            recapRepository.getActivity(profileId, period.start.toString(), period.end.toString()),
        )
        val previous = period.previous()?.let { previous ->
            previous to recapRepository.getPeriodTotals(profileId, previous.start.toString(), previous.end.toString())
        }
        activity to previous
    }

    private suspend fun collectStories(
        activity: StatisticsRecapActivity,
        previous: Pair<StatisticsRecapPeriod, StatisticsRecapPeriodTotals>?,
    ) {
        val durations = activity.segments.groupingBy { it.entryId }
            .fold(0L) { sum, segment -> sum + segment.durationMillis }
        combine(
            preferences.recapHiddenEntries.changes(),
            preferences.recapIncludeNsfw.changes(),
            nsfwSourceIds.subscribe(),
        ) { hiddenKeys, includeNsfw, nsfw ->
            val handHidden = hiddenKeys.filter { it.startsWith(hiddenPrefix) }
                .mapNotNullTo(HashSet()) { it.removePrefix(hiddenPrefix).toLongOrNull() }
            val nsfwHidden = if (includeNsfw) {
                emptySet()
            } else {
                activity.entries.filter { it.sourceId in nsfw }.mapTo(HashSet()) { it.id }
            }
            val story = buildStatisticsRecapStory(
                period = period,
                activity = activity,
                previous = previous,
                hiddenEntryIds = handHidden + nsfwHidden,
                contributions = statisticsFeature.contributions,
            )
            val titles = activity.entries.filterNot { it.id in nsfwHidden }
                .sortedByDescending { durations[it.id] ?: 0L }
                .map { RecapListedTitle(it.id, it.title, shown = it.id !in handHidden) }
            State.Success(story, titles, includeNsfw)
        }.collect { success ->
            val loads = loadCoverColors(success.story)
            // A story that opens in the theme's colours and changes to its covers' as they come would flicker.
            if (state.value !is State.Success) withTimeoutOrNull(LONGEST_COLOR_WAIT) { loads.joinAll() }
            state.update { success }
        }
    }

    /** Starts loading the colours [story] uses and doesn't have. Returns the loads of those its pages take. */
    private fun loadCoverColors(story: StatisticsRecapStory): List<Job> {
        fun load(titles: List<StatisticsRecapTitle>) = titles.distinctBy { it.entryId }.map { title ->
            coverColorLoads.getOrPut(title.entryId) {
                viewModelScope.launchIO {
                    val colors = try {
                        coverColorSlots.withPermit { imageLoaderPlatform.context.recapCoverColors(title.cover) }
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        logcat(LogPriority.WARN, error)
                        null
                    }
                    coverColors.update { it + (title.entryId to colors) }
                }
            }
        }
        val pages = load(story.pages.mapNotNull { it.featured })
        val _ = load(
            story.pages.flatMap { page ->
                when (page) {
                    is StatisticsRecapPage.TopFive -> page.titles
                    is StatisticsRecapPage.Finished -> page.titles.take(COLORED_BOOKS)
                    is StatisticsRecapPage.Summary -> page.summary.titles
                    else -> emptyList()
                }
            },
        )
        return pages
    }

    fun hide(entryId: Long) {
        preferences.recapHiddenEntries.set(preferences.recapHiddenEntries.get() + "$hiddenPrefix$entryId")
    }

    fun showAgain(entryId: Long) {
        preferences.recapHiddenEntries.set(preferences.recapHiddenEntries.get() - "$hiddenPrefix$entryId")
    }

    fun setIncludeNsfw(include: Boolean) {
        preferences.recapIncludeNsfw.set(include)
    }

    sealed interface State {
        data object Loading : State

        data object Failed : State

        /** Nothing was timed in the period. */
        data object Empty : State

        /** @param titles every title of the period, the longest read first; titles left out as 18+ aren't listed. */
        data class Success(
            val story: StatisticsRecapStory,
            val titles: List<RecapListedTitle>,
            val includeNsfw: Boolean,
        ) : State
    }
}

/** How many finished titles give their books a colour; the recap shows no more by name, and more only share these. */
const val COLORED_BOOKS = 24
private const val COLOR_LOADS_AT_ONCE = 4
private val LONGEST_COLOR_WAIT = 2.seconds

/** A title the recap can show, or leaves out while it isn't [shown]. */
data class RecapListedTitle(val entryId: Long, val title: String, val shown: Boolean)
