package eu.kanade.tachiyomi.ui.browse.feed.sidebar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.source.interactor.GetEnabledCatalogSources
import eu.kanade.domain.source.service.BrowseFeedService
import eu.kanade.tachiyomi.ui.browse.feed.FeedsViewModel
import eu.kanade.tachiyomi.ui.browse.feed.observeProfileAwareFeedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.source.service.SourceManager
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class FeedSidebarViewModel(
    browseFeedService: BrowseFeedService,
    getEnabledCatalogSources: GetEnabledCatalogSources,
    sourceManager: SourceManager,
    activeProfileProvider: ActiveProfileProvider,
) : ViewModel() {

    val state: StateFlow<FeedsViewModel.State> = observeProfileAwareFeedState(
        activeProfileIdFlow = activeProfileProvider.activeProfileIdFlow,
        enabledSources = { getEnabledCatalogSources.subscribe(it) },
        browseState = { browseFeedService.forProfile(it).state() },
        summaries = { profileId, feedIds -> browseFeedService.forProfile(profileId).summaries(feedIds) },
        sourcesLoaded = sourceManager.isInitialized,
    )
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), FeedsViewModel.State())
}
