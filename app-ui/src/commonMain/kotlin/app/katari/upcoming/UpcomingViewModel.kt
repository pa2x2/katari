package app.katari.upcoming

import androidx.compose.ui.util.fastMap
import androidx.compose.ui.util.fastMapIndexedNotNull
import androidx.lifecycle.ViewModel
import app.katari.domain.upcoming.UpcomingRelease
import app.katari.domain.upcoming.upcomingReleases
import app.katari.entry.interactions.state.EntryUpdateEligibilityFeature
import app.katari.library.update.planning.LibraryUpdateDecision
import app.katari.library.update.planning.LibraryUpdatePlanner
import app.katari.library.update.planning.LibraryUpdatePlanningContext
import app.katari.library.update.planning.LibraryUpdateRequest
import app.katari.library.update.planning.LibraryUpdateSettings
import app.katari.library.update.planning.passesWithTime
import app.katari.profiles.core.ProfileScopedStateEvent
import app.katari.profiles.core.observeProfileScopedState
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.core.util.insertSeparatorsReversed
import eu.kanade.tachiyomi.ui.base.viewmodel.GatedStateViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.YearMonth
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.yearMonth
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.interactor.GetLibraryEntries
import tachiyomi.domain.entry.model.EntryStatus
import tachiyomi.domain.entry.service.nextupdate.ExpectedRelease
import tachiyomi.domain.entry.service.nextupdate.FetchInterval
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.update.model.EntryUpdateDecisionReason
import tachiyomi.domain.library.update.repository.LibraryUpdateReportRepository
import tachiyomi.domain.library.update.repository.LibraryUpdateRulesRepository
import tachiyomi.domain.upcoming.service.UpcomingPreferences
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class, binding = binding<ViewModel>())
class UpcomingViewModel(
    val getCategories: GetCategories,
    val upcomingPreferences: UpcomingPreferences,
    private val activeProfileProvider: ActiveProfileProvider,
    private val getLibraryEntries: GetLibraryEntries,
    libraryPreferences: LibraryPreferences,
    rulesRepository: LibraryUpdateRulesRepository,
    reportRepository: LibraryUpdateReportRepository,
    private val fetchInterval: FetchInterval,
    eligibility: EntryUpdateEligibilityFeature,
) : GatedStateViewModel<UpcomingViewModel.State>(State()) {

    private val planner = LibraryUpdatePlanner(eligibility)
    private val settingsReader = LibraryUpdateSettings.Reader(libraryPreferences, rulesRepository)
    private val contextReader = LibraryUpdatePlanningContext.Reader(reportRepository, fetchInterval)

    val excludedCategories = upcomingPreferences.filterExcludedCategories
    val includedCategories = upcomingPreferences.filterIncludedCategories

    init {
        gatedScope.launch {
            observeProfileScopedState(activeProfileProvider.activeProfileIdFlow) { profileId ->
                channelFlow {
                    val library = getLibraryEntries.subscribe(profileId)
                        .shareIn(this, SharingStarted.Lazily, replay = 1)
                    combine(
                        library.mapLatest { items -> items to expectedReleases(items) },
                        categoryFilter().distinctUntilChanged(),
                        notCheckedReasons(library),
                    ) { (items, expectedReleases), filter, notChecked ->
                        val releases = items.upcomingReleases(
                            from = startOfToday(),
                            expectedReleases = expectedReleases,
                            includedCategories = filter.included,
                            excludedCategories = filter.excluded,
                        )
                        Triple(filter, releases, notChecked)
                    }
                        .distinctUntilChanged()
                        .collect(::send)
                }
            }.collectLatest { event ->
                when (event) {
                    is ProfileScopedStateEvent.Reset -> mutableState.update {
                        it.copy(
                            profileId = event.profileId,
                            isLoading = true,
                            items = emptyList(),
                            events = emptyMap(),
                            headerIndexes = emptyMap(),
                            hasActiveFilters = false,
                            dialog = null,
                        )
                    }
                    is ProfileScopedStateEvent.Value -> mutableState.update { state ->
                        val (filter, releases, notChecked) = event.value
                        val upcomingItems = releases.toUpcomingUIModels(notChecked)
                        state.copy(
                            profileId = event.profileId,
                            isLoading = false,
                            items = upcomingItems,
                            events = upcomingItems.toEvents(),
                            headerIndexes = upcomingItems.getHeaderIndexes(),
                            hasActiveFilters = filter.included.isNotEmpty() || filter.excluded.isNotEmpty(),
                        )
                    }
                }
            }
        }
    }

    /** What to expect of the still releasing entries whose expected day hasn't passed, the only upcoming ones. */
    private suspend fun expectedReleases(items: List<LibraryItem>): Map<Long, ExpectedRelease> {
        val startOfToday = startOfToday().toEpochMilliseconds()
        val entries = items.flatMap(LibraryItem::memberEntries)
            .filter { it.nextUpdate >= startOfToday && it.status in RELEASING_STATUSES }
        return fetchInterval.expectedReleases(entries).first()
    }

    /**
     * Why the next automatic update would leave out a title, by its entry id. Reasons that pass with
     * time are left out: an upcoming title is outside its release window by definition, and one not yet due will be.
     * Starts empty so the calendar doesn't wait for the library to be planned.
     */
    private fun notCheckedReasons(library: Flow<List<LibraryItem>>): Flow<Map<Long, EntryUpdateDecisionReason>> {
        return combine(library, settingsReader.changes()) { items, _ -> items }
            .mapLatest { items ->
                val now = Clock.System.now()
                planner.plan(
                    request = LibraryUpdateRequest.FollowRules(automatic = true),
                    items = items,
                    settings = settingsReader.read(now.toEpochMilliseconds()),
                    context = contextReader.read(now),
                )
                    .filterIsInstance<LibraryUpdateDecision.Leave>()
                    .filterNot { it.reason.passesWithTime }
                    .associate { it.item.entry.id to it.reason }
            }
            .onStart { emit(emptyMap()) }
    }

    private fun List<UpcomingRelease>.toUpcomingUIModels(
        notChecked: Map<Long, EntryUpdateDecisionReason>,
    ): List<UpcomingUIModel> {
        var entryCount = 0
        return fastMap { UpcomingUIModel.Item(it, notChecked[it.item.entry.id]) }
            .insertSeparatorsReversed { before, after ->
                if (after != null) entryCount++

                val beforeDate = before?.release?.expectedAt?.toLocalDate()
                val afterDate = after?.release?.expectedAt?.toLocalDate()

                if (beforeDate != afterDate && afterDate != null) {
                    UpcomingUIModel.Header(afterDate, entryCount).also { entryCount = 0 }
                } else {
                    null
                }
            }
    }

    private fun Instant.toLocalDate(): LocalDate {
        return toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date
    }

    private fun startOfToday(): Instant {
        return Clock.System.now().toLocalDate().atStartOfDayIn(TimeZoneContext.System.currentTimeZone())
    }

    private fun List<UpcomingUIModel>.toEvents(): Map<LocalDate, Int> {
        return filterIsInstance<UpcomingUIModel.Header>()
            .associate { it.date to it.entryCount }
    }

    private fun List<UpcomingUIModel>.getHeaderIndexes(): Map<LocalDate, Int> {
        return fastMapIndexedNotNull { index, upcomingUIModel ->
            if (upcomingUIModel is UpcomingUIModel.Header) {
                upcomingUIModel.date to index
            } else {
                null
            }
        }
            .toMap()
    }

    fun setSelectedYearMonth(yearMonth: YearMonth) {
        mutableState.update { it.copy(selectedYearMonth = yearMonth) }
    }

    private fun categoryFilter(): Flow<CategoryFilter> {
        return combine(
            upcomingPreferences.filterIncludedCategories.changes(),
            upcomingPreferences.filterExcludedCategories.changes(),
            ::CategoryFilter,
        )
    }

    fun resetDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    fun showFilterDialog() {
        mutableState.update { it.copy(dialog = Dialog.FilterSheet) }
    }

    fun cycleCategory(category: Category) {
        when {
            category.id in excludedCategories.get() -> {
                excludedCategories.getAndSet { it - category.id }
                includedCategories.getAndSet { it - category.id }
            }

            category.id in includedCategories.get() -> {
                includedCategories.getAndSet { it - category.id }
                excludedCategories.getAndSet { it + category.id }
            }

            else -> {
                excludedCategories.getAndSet { it - category.id }
                includedCategories.getAndSet { it + category.id }
            }
        }
    }

    private companion object {
        val RELEASING_STATUSES = setOf(EntryStatus.ONGOING, EntryStatus.PUBLISHING_FINISHED)
    }

    private data class CategoryFilter(val included: List<Long>, val excluded: List<Long>)

    data class State(
        val profileId: Long? = null,
        val selectedYearMonth: YearMonth = Clock.System.now()
            .toLocalDateTime(TimeZoneContext.System.currentTimeZone())
            .date
            .yearMonth,
        val isLoading: Boolean = true,
        val items: List<UpcomingUIModel> = listOf(),
        val events: Map<LocalDate, Int> = mapOf(),
        val headerIndexes: Map<LocalDate, Int> = mapOf(),
        val hasActiveFilters: Boolean = false,
        val dialog: Dialog? = null,
    )

    sealed interface Dialog {
        data object FilterSheet : Dialog
    }
}
