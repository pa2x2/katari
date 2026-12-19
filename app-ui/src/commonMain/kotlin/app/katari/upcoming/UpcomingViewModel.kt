package app.katari.upcoming

import androidx.compose.runtime.Immutable
import androidx.compose.ui.util.fastMap
import androidx.compose.ui.util.fastMapIndexedNotNull
import androidx.lifecycle.ViewModel
import app.katari.domain.upcoming.interactor.GetUpcomingEntries
import app.katari.entry.interactions.state.EntryUpdateEligibilityFeature
import app.katari.library.update.planning.LibraryUpdateDecision
import app.katari.library.update.planning.LibraryUpdatePlanner
import app.katari.library.update.planning.LibraryUpdatePlanningContext
import app.katari.library.update.planning.LibraryUpdateRequest
import app.katari.library.update.planning.LibraryUpdateSettings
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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.YearMonth
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.yearMonth
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.interactor.GetLibraryEntries
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.service.nextupdate.FetchInterval
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.update.model.EntryUpdateDecisionReason
import tachiyomi.domain.library.update.repository.LibraryUpdateReportRepository
import tachiyomi.domain.library.update.repository.LibraryUpdateRulesRepository
import tachiyomi.domain.source.service.HiddenSourceIds
import tachiyomi.domain.upcoming.service.UpcomingPreferences
import kotlin.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class, binding = binding<ViewModel>())
class UpcomingViewModel(
    private val getUpcomingEntries: GetUpcomingEntries,
    val getCategories: GetCategories,
    val upcomingPreferences: UpcomingPreferences,
    private val hiddenSourceIds: HiddenSourceIds,
    private val activeProfileProvider: ActiveProfileProvider,
    private val getLibraryEntries: GetLibraryEntries,
    libraryPreferences: LibraryPreferences,
    rulesRepository: LibraryUpdateRulesRepository,
    reportRepository: LibraryUpdateReportRepository,
    fetchInterval: FetchInterval,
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
                combine(
                    getUpcomingItemPreferenceFlow(profileId)
                        .distinctUntilChanged()
                        .flatMapLatest { preferences ->
                            getUpcomingEntries.subscribe(
                                profileId = profileId,
                                excludedCategories = preferences.filterExcludedCategories,
                                includedCategories = preferences.filterIncludedCategories,
                                hiddenSources = preferences.hiddenSources,
                            )
                                .distinctUntilChanged()
                                .map { preferences to it }
                        },
                    notCheckedReasons(profileId),
                ) { (preferences, entries), notChecked -> Triple(preferences, entries, notChecked) }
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
                        val (preferences, entries, notChecked) = event.value
                        val upcomingItems = entries.toUpcomingUIModels(notChecked)
                        state.copy(
                            profileId = event.profileId,
                            isLoading = false,
                            items = upcomingItems,
                            events = upcomingItems.toEvents(),
                            headerIndexes = upcomingItems.getHeaderIndexes(),
                            hasActiveFilters = preferences.filterIncludedCategories.isNotEmpty() ||
                                preferences.filterExcludedCategories.isNotEmpty(),
                        )
                    }
                }
            }
        }
    }

    /**
     * Why the next automatic update would leave out an entry, by entry and merged member id. Reasons that pass with
     * time are left out: an upcoming entry is outside its release window by definition, and one not yet due will be.
     * Starts empty so the calendar doesn't wait for the library to be planned.
     */
    private fun notCheckedReasons(profileId: Long): Flow<Map<Long, EntryUpdateDecisionReason>> {
        return combine(getLibraryEntries.subscribe(profileId), settingsReader.changes()) { items, _ -> items }
            .mapLatest { items ->
                val now = Clock.System.now()
                planner.plan(
                    request = LibraryUpdateRequest.FollowRules(automatic = true),
                    items = items,
                    settings = settingsReader.read(now.toEpochMilliseconds()),
                    context = contextReader.read(now),
                )
                    .filterIsInstance<LibraryUpdateDecision.Leave>()
                    .filter { it.reason !in PASSING_REASONS }
                    .flatMap { leave ->
                        (listOf(leave.item.entry) + leave.item.memberEntries).map { it.id to leave.reason }
                    }
                    .toMap()
            }
            .onStart { emit(emptyMap()) }
    }

    private fun List<Entry>.toUpcomingUIModels(
        notChecked: Map<Long, EntryUpdateDecisionReason>,
    ): List<UpcomingUIModel> {
        var entryCount = 0
        return fastMap { UpcomingUIModel.Item(it, notChecked[it.id]) }
            .insertSeparatorsReversed { before, after ->
                if (after != null) entryCount++

                val beforeDate = before?.entry
                    ?.expectedNextUpdate
                    ?.toLocalDateTime(TimeZoneContext.System.currentTimeZone())
                    ?.date
                val afterDate = after?.entry
                    ?.expectedNextUpdate
                    ?.toLocalDateTime(TimeZoneContext.System.currentTimeZone())
                    ?.date

                if (beforeDate != afterDate && afterDate != null) {
                    UpcomingUIModel.Header(afterDate, entryCount).also { entryCount = 0 }
                } else {
                    null
                }
            }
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

    private fun getUpcomingItemPreferenceFlow(profileId: Long): Flow<ItemPreferences> {
        return combine(
            upcomingPreferences.filterExcludedCategories.changes(),
            upcomingPreferences.filterIncludedCategories.changes(),
            hiddenSourceIds.subscribe(profileId),
        ) { excluded, included, hiddenSources ->
            ItemPreferences(
                filterExcludedCategories = excluded,
                filterIncludedCategories = included,
                hiddenSources = hiddenSources,
            )
        }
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

    @Immutable
    private data class ItemPreferences(
        val filterExcludedCategories: List<Long>,
        val filterIncludedCategories: List<Long>,
        val hiddenSources: Set<Long>,
    )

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

    private companion object {
        val PASSING_REASONS = setOf(
            EntryUpdateDecisionReason.OUTSIDE_RELEASE_PERIOD,
            EntryUpdateDecisionReason.NOT_DUE,
        )
    }
}
