package app.katari.sourcemigration.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.sourcemigration.session.SourceMigrationSessionStore
import app.katari.sourcemigration.session.model.SourceMigrationDiscoveryDepth
import app.katari.sourcemigration.session.model.SourceMigrationSession
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import app.katari.sourcemigration.session.model.SourceMigrationSessionStage
import app.katari.sourcemigration.work.SourceMigrationReviewVisibility
import app.katari.sourcemigration.work.SourceMigrationWorkScheduler
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.asEntryCover
import tachiyomi.domain.source.service.SourceInfoNames

@AssistedInject
internal class SourceMigrationReviewViewModel(
    @Assisted private val sessionId: SourceMigrationSessionId,
    private val sessionStore: SourceMigrationSessionStore,
    private val workScheduler: SourceMigrationWorkScheduler,
    private val reviewVisibility: SourceMigrationReviewVisibility,
    private val sourceNames: SourceInfoNames,
    private val getEntry: GetEntry,
    private val networkConnectivity: NetworkConnectivity,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(sessionId: SourceMigrationSessionId): SourceMigrationReviewViewModel
    }

    val state: StateFlow<SourceMigrationReviewState>
        field = MutableStateFlow<SourceMigrationReviewState>(SourceMigrationReviewState())

    init {
        viewModelScope.launchIO {
            networkConnectivity.state().collectLatest { network ->
                state.update { it.copy(isOffline = !network.isOnline) }
            }
        }
        viewModelScope.launchIO {
            // A session's members never change, while it changes with every replacement found
            var members: Map<Long, Entry>? = null
            sessionStore.observe(sessionId).collectLatest { session ->
                val memberEntries = members ?: session?.memberEntries()?.also { members = it }
                state.update { state ->
                    val discoveryActive = session?.stage in DISCOVERY_STAGES
                    val filter = when {
                        discoveryActive && state.filter !in DISCOVERY_FILTERS -> SourceMigrationReviewFilter.ALL
                        !discoveryActive && state.filter in DISCOVERY_ONLY_FILTERS -> SourceMigrationReviewFilter.ALL
                        else -> state.filter
                    }
                    state.copy(
                        isLoaded = true,
                        session = session,
                        originSourceName = session?.let { sourceNames.of(it.originSourceId) }.orEmpty(),
                        groups = session?.toReviewGroups(memberEntries.orEmpty()).orEmpty(),
                        filter = filter,
                    )
                }
            }
        }
    }

    /** Called while the review screen is in front, and [hidden] once it no longer is. */
    fun shown() {
        reviewVisibility.shown(sessionId)
    }

    fun hidden() {
        reviewVisibility.hidden(sessionId)
    }

    fun setFilter(filter: SourceMigrationReviewFilter) {
        state.update { it.copy(filter = filter) }
    }

    fun setIncluded(sourceEntryId: Long, included: Boolean) {
        viewModelScope.launchIO {
            sessionStore.setItemIncluded(sessionId, sourceEntryId, included)
        }
    }

    fun toggleGroup(groupId: Long) {
        val group = state.value.groups.firstOrNull { it.id == groupId } ?: return
        val included = !group.allReadyMappingsIncluded
        viewModelScope.launchIO {
            group.readyMappings.forEach { mapping ->
                sessionStore.setItemIncluded(sessionId, mapping.item.sourceEntryId, included)
            }
        }
    }

    fun startExecution() {
        if (state.value.actionInProgress) return
        state.update { it.copy(actionInProgress = true) }
        viewModelScope.launchIO {
            val _ = workScheduler.startExecution(sessionId)
            state.update { it.copy(actionInProgress = false) }
        }
    }

    fun pauseDiscovery() {
        viewModelScope.launchIO { workScheduler.pauseDiscovery(sessionId) }
    }

    fun startDiscovery() {
        viewModelScope.launchIO { val _ = workScheduler.startDiscovery(sessionId) }
    }

    fun resumeDiscovery() {
        viewModelScope.launchIO { val _ = workScheduler.startDiscovery(sessionId) }
    }

    fun discardPreparation() {
        if (state.value.actionInProgress) return
        state.update { it.copy(actionInProgress = true) }
        viewModelScope.launchIO {
            val discarded = withContext(NonCancellable) {
                runCatching { workScheduler.discardPreparation(sessionId) }.getOrDefault(false)
            }
            state.update {
                it.copy(
                    actionInProgress = false,
                    discardCompleted = discarded,
                )
            }
        }
    }

    fun retryUnresolved() {
        if (state.value.actionInProgress || state.value.unresolvedCount == 0) return
        state.update { it.copy(actionInProgress = true) }
        viewModelScope.launchIO {
            val _ = workScheduler.restartUnresolvedDiscovery(
                sessionId = sessionId,
                depth = SourceMigrationDiscoveryDepth.BROAD,
            )
            state.update { it.copy(actionInProgress = false) }
        }
    }

    fun pauseExecution() {
        viewModelScope.launchIO { workScheduler.pauseExecution(sessionId) }
    }

    fun resumeExecution() {
        viewModelScope.launchIO { val _ = workScheduler.startExecution(sessionId) }
    }

    private suspend fun SourceMigrationSession.memberEntries(): Map<Long, Entry> =
        getEntry.await(groups.flatMap { it.members }.map { it.entryId }).associateBy(Entry::id)

    private fun SourceMigrationSession.toReviewGroups(entries: Map<Long, Entry>): List<SourceMigrationReviewGroup> {
        val itemByEntryId = items.associateBy { item -> item.sourceEntryId }
        return groups.map { group ->
            SourceMigrationReviewGroup(
                id = group.groupId,
                visibleEntryId = group.visibleEntryId,
                title = entries[group.visibleEntryId]?.displayTitle ?: group.visibleTitle,
                memberCount = group.members.size,
                mappings = group.members
                    .filter { member -> member.selected }
                    .mapNotNull { member -> itemByEntryId[member.entryId] }
                    .map { item ->
                        SourceMigrationReviewMapping(
                            item = item,
                            sourceTitle = entries[item.sourceEntryId]?.displayTitle ?: item.sourceTitle,
                            sourceCover = entries[item.sourceEntryId]?.asEntryCover()
                                ?: coverOutsideLibrary(item.sourceId, item.sourceThumbnailUrl),
                            sourceName = sourceNames.of(item.sourceId),
                            targetSourceName = item.targetSourceId?.let(sourceNames::of),
                        )
                    },
                notSelectedMembers = group.members
                    .filterNot { member -> member.selected }
                    .map { member ->
                        SourceMigrationReviewMember(
                            member = member,
                            title = entries[member.entryId]?.displayTitle ?: member.title,
                            cover = entries[member.entryId]?.asEntryCover()
                                ?: coverOutsideLibrary(member.sourceId, member.thumbnailUrl),
                            sourceName = sourceNames.of(member.sourceId),
                        )
                    },
            )
        }
    }

    private companion object {
        val DISCOVERY_STAGES = setOf(
            SourceMigrationSessionStage.DISCOVERY_QUEUED,
            SourceMigrationSessionStage.DISCOVERING,
            SourceMigrationSessionStage.DISCOVERY_PAUSED,
        )
        val DISCOVERY_FILTERS = setOf(
            SourceMigrationReviewFilter.ALL,
            SourceMigrationReviewFilter.READY,
            SourceMigrationReviewFilter.FOUND,
            SourceMigrationReviewFilter.SEARCHING,
            SourceMigrationReviewFilter.NO_MATCH,
        )
        val DISCOVERY_ONLY_FILTERS = setOf(
            SourceMigrationReviewFilter.FOUND,
            SourceMigrationReviewFilter.SEARCHING,
        )
    }
}
