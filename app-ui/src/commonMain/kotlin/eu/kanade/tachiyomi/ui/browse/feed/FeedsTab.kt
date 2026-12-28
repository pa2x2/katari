package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.core.common.HomeScreenTabs
import app.katari.core.platform.currentPlatformContext
import app.katari.coverlayout.SourceCoverLayoutSettings
import app.katari.coverlayout.collectSourceLayout
import app.katari.coverlayout.rememberSourceCoverSizing
import app.katari.entry.interactions.media.EntryImmersiveSourceAvailability
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.OpenInNew
import app.katari.icons.materialsymbols.rounded.Add
import app.katari.icons.materialsymbols.rounded.Edit
import app.katari.icons.materialsymbols.rounded.FilterList
import app.katari.icons.materialsymbols.rounded.Tune
import app.katari.icons.materialsymbols.rounded.VisibilityOff
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.layout.FramedContent
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.FloatingToolbarBox
import app.katari.presentation.kit.navigation.FullWindowContent
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.refresh.PullRefresh
import app.katari.presentation.kit.refresh.refreshAppBarAction
import app.katari.presentation.kit.sheet.rememberPopoverAnchor
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.profiles.ui.switcher.ActiveProfileButton
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedContentMode
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.domain.source.model.toListing
import eu.kanade.presentation.browse.components.CatalogEntryActionsMenu
import eu.kanade.presentation.browse.components.entryOpenLabel
import eu.kanade.presentation.more.settings.screen.BrowseLongPressActionsScreen
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.ui.browse.catalog.BrowseLongPressOutcome
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogImmersiveLibraryMenu
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogScreen
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogScreenEventsEffect
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogViewModel
import eu.kanade.tachiyomi.ui.browse.catalog.SourceFeedWithdrawnException
import eu.kanade.tachiyomi.ui.browse.feed.add.AddFeedSheet
import eu.kanade.tachiyomi.ui.browse.feed.manage.ManageFeedsSheet
import eu.kanade.tachiyomi.ui.browse.feed.manage.RenameFeedDialog
import eu.kanade.tachiyomi.ui.browse.feed.switcher.FeedNavigationBar
import eu.kanade.tachiyomi.ui.browse.feed.switcher.FeedPickerPopover
import eu.kanade.tachiyomi.ui.browse.immersive.EntryImmersiveViewModel
import eu.kanade.tachiyomi.ui.browse.source.browse.preset.displayName
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import eu.kanade.tachiyomi.ui.entry.open.rememberEntryOpenMessages
import eu.kanade.tachiyomi.ui.entry.open.rememberEntryOpener
import eu.kanade.tachiyomi.ui.home.LocalHomeContentReadiness
import eu.kanade.tachiyomi.ui.home.navigation.rememberBarSyncAction
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import tachiyomi.core.common.Constants
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.source.model.CatalogListItem
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

data object FeedsTab : Tab {

    private val reselectEvent = Channel<Unit>()

    // Kept until the screen has its feeds to pick from
    private val feedRequests = Channel<FeedRequest>(Channel.CONFLATED)

    /**
     * The feed the screen shows, or showed last before a screen opened over it, which the sidebar marks while Feeds is
     * open; null while it has none to show.
     */
    internal val shownFeedId: StateFlow<String?>
        field = MutableStateFlow<String?>(null)

    /** Has the screen show [feedId] once it's open, as picking it in the sidebar does. */
    internal fun requestFeed(feedId: String) {
        feedRequests.trySend(FeedRequest(feedId))
    }

    /** Has the screen show [feedId] once it's open, asking for its new name. */
    internal fun requestRename(feedId: String) {
        feedRequests.trySend(FeedRequest(feedId, renames = true))
    }

    /** Has the screen show [feedId] once it's open, saying it was just added. */
    internal fun showAddedFeed(feedId: String) {
        feedRequests.trySend(FeedRequest(feedId, added = true))
    }

    override val options: TabOptions
        @Composable
        get() = TabOptions(
            index = 6u,
            title = stringResource(MR.strings.feeds),
        )

    override suspend fun onReselect(navigator: Navigator) {
        reselectEvent.send(Unit)
    }

    @Composable
    override fun Content() {
        FeedsScreen(
            reselectEvents = reselectEvent.receiveAsFlow(),
            feedRequests = feedRequests.receiveAsFlow(),
            onShownFeedChange = { shownFeedId.value = it },
        )

        val contentReadiness = LocalHomeContentReadiness.current
        LaunchedEffect(Unit) {
            contentReadiness.onContentReady()
        }
    }
}

@Composable
private fun Screen.FeedsScreen(
    reselectEvents: Flow<Unit>,
    feedRequests: Flow<FeedRequest>,
    onShownFeedChange: (String?) -> Unit,
    contentMode: SourceFeedContentMode = SourceFeedContentMode.Browse,
) {
    val navigator = LocalNavigator.currentOrThrow
    val graph = LocalAppUiGraph.current
    val profileManager = remember { graph.profileManager }
    val viewModel = assistedMetroViewModel<FeedsViewModel, FeedsViewModel.Factory> { create(contentMode) }
    val state by viewModel.state.collectAsState()
    // The profile whose feeds the state holds: right after a switch, those are still the previous profile's
    val activeProfileId = state.profileId ?: profileManager.activeProfileId
    ReportsFeedVisits(viewModel.visits, navigator, state.profileId)
    // Saved with the screen: on desktop the player opens over it as a screen of its own, and coming back from an episode
    // opened from the immersive feed returns to it.
    var feedViewMode by rememberSaveable { mutableStateOf(FeedViewMode.Regular) }
    var shownFeedActions by remember { mutableStateOf<ShownFeedActions?>(null) }
    var renamingFeedId by rememberSaveable { mutableStateOf<String?>(null) }
    var feedListOpen by remember { mutableStateOf(false) }
    val activeFeed = viewModel.activeFeed()
    val shownFeedId = activeFeed?.id
    val browseHidesLibraryItems by remember(activeProfileId) {
        graph.profileSourcePreferences.forProfile(activeProfileId).hideInLibraryItems
    }.collectAsState()
    val hidesLibraryItems = activeFeed?.let { state.hidesLibraryItems(it, browseHidesLibraryItems) } == true
    val highestContentRating by remember(activeProfileId) {
        graph.profileSourcePreferences.forProfile(activeProfileId).highestContentRating
    }.collectAsState()
    val itemFilter = FeedItemFilter(hidesLibraryItems, highestContentRating)
    // The sidebar lists the feeds where there is one, so the screen has no list of its own to open
    val hasFeedList by rememberUpdatedState(shownFeedId != null && !currentWindowLayout().usesSidebar)
    LaunchedEffect(reselectEvents) {
        reselectEvents.collect { if (hasFeedList) feedListOpen = true }
    }
    LaunchedEffect(shownFeedId) { onShownFeedChange(shownFeedId) }
    val snackbarHostState = remember { SnackbarHostState() }
    val feedAddedMessage = stringResource(MR.strings.browse_feed_added_message)
    LaunchedEffect(state.sourcesLoaded) {
        if (!state.sourcesLoaded) return@LaunchedEffect
        feedRequests.collect { request ->
            viewModel.selectFeed(request.feedId)
            if (request.renames) renamingFeedId = request.feedId
            if (request.added) launch { snackbarHostState.showSnackbar(feedAddedMessage) }
        }
    }
    val chromeVisible = feedViewMode == FeedViewMode.Regular
    val syncAction = rememberBarSyncAction(HomeScreenTabs.Feeds, navigator)
    val actions = buildList {
        syncAction?.let(::add)
        add(
            AppBar.Action(
                title = stringResource(MR.strings.browse_feed_add),
                icon = MaterialSymbols.Rounded.Add,
                onClick = viewModel::showCreateDialog,
            ),
        )
        val shown = shownFeedActions
        if (shown != null && activeFeed != null) {
            add(refreshAppBarAction(onClick = shown.refresh, enabled = !shown.refreshing))
            add(
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.browse_feed_rename_title),
                    onClick = { renamingFeedId = activeFeed.id },
                    icon = MaterialSymbols.Rounded.Edit,
                ),
            )
            shown.editFilters?.let { editFilters ->
                add(
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.browse_feed_edit_filters),
                        onClick = editFilters,
                        icon = MaterialSymbols.Rounded.FilterList,
                    ),
                )
            }
            add(
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.action_open_named, shown.source.name),
                    onClick = {
                        navigator.push(
                            CatalogScreen(
                                shown.source.id,
                                listingQuery = shown.preset.toListing().requestQuery,
                                preset = shown.preset,
                            ),
                        )
                    },
                    icon = MaterialSymbols.AutoMirroredRounded.OpenInNew,
                ),
            )
            add(
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.pref_hide_in_library_items),
                    onClick = { viewModel.setHidesLibraryItems(activeFeed.id, !hidesLibraryItems) },
                    icon = MaterialSymbols.Rounded.VisibilityOff,
                    checked = hidesLibraryItems,
                ),
            )
        }
        add(
            AppBar.OverflowAction(
                title = stringResource(MR.strings.browse_manage_feeds),
                onClick = viewModel::showManageDialog,
                icon = MaterialSymbols.Rounded.Tune,
                group = 1,
            ),
        )
        if (shown != null) {
            add(
                AppBar.OverflowAction(
                    title = stringResource(platformPresentation.longPressActionsForSourceLabel, shown.source.name),
                    onClick = { navigator.push(BrowseLongPressActionsScreen(shown.source.id)) },
                    icon = platformPresentation.pointerIcon,
                    group = 1,
                ),
            )
        }
    }

    Scaffold(
        // The immersive feed lays out the whole window itself
        frame = if (chromeVisible) ScreenFrame.Covers else ScreenFrame.Window,
        topBar = {
            if (chromeVisible) {
                AppBar(
                    title = stringResource(MR.strings.feeds),
                    actions = {
                        AppBarActions(actions)
                        ActiveProfileButton()
                    },
                )
            }
        },
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        FramedContent(
            modifier = Modifier.padding(top = if (chromeVisible) contentPadding.calculateTopPadding() else 0.dp),
        ) {
            FeedsTabContent(
                activeProfileId = activeProfileId,
                state = state,
                viewModel = viewModel,
                navigator = navigator,
                contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                snackbarHostState = snackbarHostState,
                contentMode = contentMode,
                feedViewMode = feedViewMode,
                onFeedViewModeChange = { feedViewMode = it },
                itemFilter = itemFilter,
                onShownFeedActionsChange = { shownFeedActions = it },
                onRenameFeed = { renamingFeedId = it },
                feedListOpen = feedListOpen,
                onFeedListOpenChange = { feedListOpen = it },
            )
        }
    }

    val renamingFeed = renamingFeedId?.let { feedId -> state.feeds.firstOrNull { it.id == feedId } }
    val renamingPreset = renamingFeed?.let(state::presetFor)
    if (renamingFeed != null && renamingPreset != null) {
        RenameFeedDialog(
            currentTitle = renamingFeed.title,
            presetName = renamingPreset.displayName(),
            onDismissRequest = { renamingFeedId = null },
            onConfirm = { title ->
                renamingFeedId = null
                viewModel.renameFeed(renamingFeed.id, title)
            },
        )
    }
}

private data class FeedRequest(val feedId: String, val added: Boolean = false, val renames: Boolean = false)

/** What the app bar does with the feed the screen shows; null while it shows none. */
private data class ShownFeedActions(
    val source: Source,
    val preset: SourceFeedPreset,
    val refreshing: Boolean,
    val refresh: () -> Unit,
    /** Opens the feed's filters; null while its preset is a built-in listing or its filters haven't loaded. */
    val editFilters: (() -> Unit)?,
)

internal enum class FeedViewMode {
    Regular,
    Immersive,
}

@Composable
private fun Screen.FeedsTabContent(
    activeProfileId: Long,
    state: FeedsViewModel.State,
    viewModel: FeedsViewModel,
    navigator: Navigator,
    contentPadding: PaddingValues,
    snackbarHostState: SnackbarHostState,
    contentMode: SourceFeedContentMode,
    feedViewMode: FeedViewMode,
    onFeedViewModeChange: (FeedViewMode) -> Unit,
    itemFilter: FeedItemFilter,
    onShownFeedActionsChange: (ShownFeedActions?) -> Unit,
    onRenameFeed: (String) -> Unit,
    feedListOpen: Boolean,
    onFeedListOpenChange: (Boolean) -> Unit,
) {
    if (!state.sourcesLoaded) {
        LoadingScreen()
        return
    }

    val activeFeed = viewModel.activeFeed()
    val activeSource = activeFeed?.let { state.sourceFor(it.sourceId) }
    val activePreset = activeFeed?.let(state::presetFor)
    val graph = LocalAppUiGraph.current
    val timelineStore = viewModel { ShownFeedTimelineStore() }
    val sourceManager = remember { graph.sourceManager }
    val webViewDestination = remember { graph.webViewDestination }
    val immersiveFeature = remember { graph.entryImmersiveFeature }
    val immersiveAvailable = immersiveFeature.sourceAvailability(
        activeSource?.let { sourceManager.get(it.id) },
    ) is EntryImmersiveSourceAvailability.Available
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val feedTurnedOnMessage = stringResource(MR.strings.browse_feed_turned_on_message)
    val feedRemovedMessage = stringResource(MR.strings.browse_feed_removed)
    val undoLabel = stringResource(MR.strings.action_undo)
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(activeFeed?.id, immersiveAvailable) {
        if (!immersiveAvailable && feedViewMode == FeedViewMode.Immersive) {
            onFeedViewModeChange(FeedViewMode.Regular)
        }
    }

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = feedViewMode == FeedViewMode.Immersive,
        onBackCompleted = { onFeedViewModeChange(FeedViewMode.Regular) },
    )

    val openSeries: (FeedListItem) -> Unit = { item ->
        when (val entryItem = item.entry) {
            is CatalogListItem.EntryItem -> {
                navigator.push(EntryScreen(entryItem.entry.id, fromSource = true))
            }
        }
    }
    val openMessages = rememberEntryOpenMessages()
    val context = currentPlatformContext()
    val opener = rememberEntryOpener()
    // A release opens its chapter where its entry's type opens chapters here
    val openItem: (FeedListItem) -> Unit = { item ->
        val entry = (item.entry as CatalogListItem.EntryItem).entry
        val chapter = item.chapterToRead()
        if (chapter != null && graph.entryOpenFeature.isApplicable(entry.type)) {
            scope.launch { openMessages.report(entry.type, graph.entryOpenFeature.open(context, entry, chapter)) }
        } else {
            opener.open(entry, fromSource = true)
        }
    }

    if (state.enabledFeeds.isEmpty()) {
        val allOff = state.feeds.isNotEmpty()
        EmptyScreen(
            message = if (allOff) {
                stringResource(MR.strings.browse_feeds_all_off) + "\n" +
                    stringResource(MR.strings.browse_feeds_all_off_summary)
            } else {
                stringResource(MR.strings.browse_feeds_empty) + "\n" +
                    stringResource(MR.strings.browse_feeds_empty_summary)
            },
            modifier = Modifier.padding(contentPadding),
            actions = listOf(
                if (allOff) {
                    EmptyScreenAction(
                        stringRes = MR.strings.browse_manage_feeds,
                        icon = MaterialSymbols.Rounded.Tune,
                        onClick = viewModel::showManageDialog,
                    )
                } else {
                    EmptyScreenAction(
                        stringRes = MR.strings.browse_feed_add,
                        icon = MaterialSymbols.Rounded.Add,
                        onClick = viewModel::showCreateDialog,
                    )
                },
            ),
        )
    } else if (activeFeed != null && activeSource != null && activePreset != null) {
        val enabledFeeds = state.enabledFeeds
        val layoutPreferences = remember(activeProfileId) { graph.profileSourcePreferences.forProfile(activeProfileId) }
        val layout by collectSourceLayout(layoutPreferences, activeFeed.sourceId)
        val sizing = rememberSourceCoverSizing(layoutPreferences, activeFeed.sourceId, layout)
        val feedPickerAnchor = rememberPopoverAnchor()
        var jumpToNewestRequest by remember(activeFeed.id) { mutableIntStateOf(0) }

        Column(
            modifier = Modifier.pointerInput(Unit) {},
        ) {
            key(activeProfileId, activeFeed.id, activePreset, itemFilter) {
                val actionModel = assistedMetroViewModel<CatalogViewModel, CatalogViewModel.Factory>(
                    key = "feed-actions-$activeProfileId-${activeFeed.id}-${activePreset.hashCode()}",
                ) {
                    create(
                        sourceId = activeSource.id,
                        listingQuery = activePreset.toListing().requestQuery,
                        initialGenre = null,
                        migrationEntryType = null,
                        initialFilterSnapshot = activePreset.filters,
                        initialPresetId = activePreset.id,
                        openFilterSheetOnStart = false,
                        feedProfileId = activeProfileId,
                    )
                }
                val actionState by actionModel.state.collectAsState()
                CatalogScreenEventsEffect(actionModel, snackbarHostState)
                val timelineKey = "$activeProfileId-${activeFeed.id}-${activePreset.hashCode()}-$itemFilter"
                val timelineModel =
                    viewModel(
                        viewModelStoreOwner = timelineStore.forTimeline(timelineKey),
                        key = timelineKey,
                    ) {
                        val browseFeedService = graph.browseFeedService.forProfile(activeProfileId)
                        val items = graph.feedEntryItemsFactory.create(activeSource.id)
                        FeedViewModel(
                            feedId = activeFeed.id,
                            chronological = activePreset.chronological,
                            browseFeedService = browseFeedService,
                            filter = itemFilter,
                            source = items,
                            pages = feedPages(graph, activeFeed.id, activePreset, browseFeedService, items),
                            use = viewModel.use,
                            visits = viewModel.visits.current,
                        )
                    }
                val timelineState by timelineModel.state.collectAsState()
                val timelineRefreshing = timelineState.isRefreshing
                LaunchedEffect(timelineState.error) {
                    val withdrawn = timelineState.error as? SourceFeedWithdrawnException ?: return@LaunchedEffect
                    viewModel.recheckSourceFeeds(withdrawn.sourceId)
                }
                val filtersEditable = activePreset in state.presets && actionModel.draftCustomPreset() != null &&
                    actionState.filtersOffered == true
                LaunchedEffect(timelineModel, timelineRefreshing, filtersEditable) {
                    onShownFeedActionsChange(
                        ShownFeedActions(
                            source = activeSource,
                            preset = activePreset,
                            refreshing = timelineRefreshing,
                            refresh = timelineModel::refresh,
                            editFilters = actionModel::openFilterSheet.takeIf { filtersEditable },
                        ),
                    )
                }
                DisposableEffect(timelineModel) { onDispose { onShownFeedActionsChange(null) } }
                FeedTimelineMessages(timelineModel, snackbarHostState)
                val immersiveModel = metroViewModel<EntryImmersiveViewModel>(
                    key = "feed-immersive-$activeProfileId-${activeFeed.id}",
                )
                val catalogSource = actionModel.catalogSource
                val homeUrl = actionModel.homeUrl
                val openWebView = if (webViewDestination.isAvailable && catalogSource != null && homeUrl != null) {
                    {
                        navigator.push(
                            webViewDestination.screen(
                                url = homeUrl,
                                title = catalogSource.name,
                                sourceId = catalogSource.id,
                                headers = emptyMap(),
                            ),
                        )
                    }
                } else {
                    null
                }

                if (actionState.repairNeedsSave) {
                    FeedPresetRepairNotice(onRepair = actionModel::openFilterSheet)
                }
                FeedSourceNotice(
                    feed = activeFeed,
                    sourceName = activeSource.name,
                    state = state,
                    onRemove = {
                        scope.launch {
                            val removed = viewModel.removeFeed(activeFeed.id) ?: return@launch
                            val picked = snackbarHostState.showSnackbar(
                                feedRemovedMessage,
                                actionLabel = undoLabel,
                                withDismissAction = true,
                            )
                            if (picked) viewModel.restoreFeed(removed)
                        }
                    },
                    onSeeFeeds = { viewModel.showCreateDialog(activeSource.id) },
                    onClose = { viewModel.closeSourceFeedsNote(activeFeed.id) },
                )
                if (actionState.dialog == CatalogViewModel.Dialog.Filter) {
                    FeedFilterSheet(actionModel, actionState)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .reportsFeedUse(viewModel.use),
                ) {
                    if (feedViewMode == FeedViewMode.Immersive) {
                        HoldsFeedUse(viewModel.use)
                        FullWindowContent(Modifier.fillMaxSize()) {
                            EntryImmersiveFeedContent(
                                timelineModel = timelineModel,
                                immersiveModel = immersiveModel,
                                snackbarHostState = snackbarHostState,
                                activeSource = activeSource,
                                feedLabel = rememberFeedLabel(activeFeed, activeSource, activePreset),
                                onShowFeedPicker = { onFeedListOpenChange(true) },
                                feedPickerAnchor = feedPickerAnchor,
                                onExitImmersive = { onFeedViewModeChange(FeedViewMode.Regular) },
                                onEntryClick = { navigator.push(EntryScreen(it.id, fromSource = true)) },
                                onLibraryAction = actionModel::chooseLibraryAction,
                                libraryMenu = { CatalogImmersiveLibraryMenu(actionModel, it) },
                                onWebViewClick = openWebView,
                                onPagingBlockedChange = {},
                                jumpToNewestRequest = jumpToNewestRequest,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else {
                        FloatingToolbarBox(
                            bottomPadding = contentPadding.calculateBottomPadding(),
                            toolbar = {
                                FeedNavigationBar(
                                    feeds = enabledFeeds,
                                    selectedFeed = activeFeed,
                                    showsSwitcher = !currentWindowLayout().usesSidebar,
                                    feedListOpen = feedListOpen,
                                    onFeedListOpenChange = onFeedListOpenChange,
                                    displayMode = layout.displayMode,
                                    displaySettings = {
                                        SourceCoverLayoutSettings(
                                            preferences = layoutPreferences,
                                            sourceId = activeFeed.sourceId,
                                            sourceName = activeSource.name,
                                            layout = layout,
                                            sizing = sizing,
                                        )
                                    },
                                    sourceFor = state::sourceFor,
                                    presetFor = state::presetFor,
                                    summaries = state.summaries,
                                    immersiveAvailable = immersiveAvailable,
                                    onFeedViewModeChange = onFeedViewModeChange,
                                    onFeedSelect = viewModel::selectFeed,
                                    onRenameFeed = { onRenameFeed(activeFeed.id) },
                                    onAddFeed = viewModel::showCreateDialog,
                                    onManageFeeds = viewModel::showManageDialog,
                                )
                            },
                            modifier = Modifier.fillMaxSize(),
                        ) { toolbarPadding ->
                            PullRefresh(
                                refreshing = timelineState.isRefreshing,
                                enabled = true,
                                onRefresh = { timelineModel.refresh() },
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                CatalogFeedBrowseContent(
                                    source = catalogSource,
                                    viewModel = timelineModel,
                                    sizing = sizing,
                                    displayMode = layout.displayMode,
                                    showsTypeBadge = actionModel.showsTypeBadge,
                                    snackbarHostState = snackbarHostState,
                                    contentPadding = toolbarPadding,
                                    onWebViewClick = openWebView,
                                    onHelpClick = { uriHandler.openUri(Constants.URL_HELP_TROUBLESHOOTING) },
                                    onItemClick = openItem,
                                    itemMenu = { item ->
                                        val chooser = actionState.dialog as?
                                            CatalogViewModel.Dialog.LibraryActionChooser
                                        if (chooser != null && chooser.entry.id == item.entry.id) {
                                            CatalogEntryActionsMenu(
                                                favorite = chooser.entry.favorite,
                                                onDismissRequest = actionModel::dismissDialog,
                                                onLibraryAction = {
                                                    actionModel.dismissDialog()
                                                    actionModel.confirmBrowseLibraryAction(chooser.entry)
                                                },
                                                onMergeWith = {
                                                    actionModel.showMergeTargetPicker(chooser.entry)
                                                }.takeIf { chooser.offersMergeWith },
                                                openLabel = if (item.isRelease) {
                                                    stringResource(MR.strings.action_open_series)
                                                } else {
                                                    entryOpenLabel(chooser.entry)
                                                },
                                                onOpen = {
                                                    actionModel.dismissDialog()
                                                    openSeries(item)
                                                },
                                            )
                                        }
                                    },
                                    onItemLongClick = { item ->
                                        scope.launch {
                                            val outcome = withIOContext {
                                                actionModel.onItemLongClick(item.entry, isRelease = item.isRelease)
                                            }
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            when (outcome) {
                                                BrowseLongPressOutcome.StartImmersive -> {
                                                    timelineModel.saveAnchor(
                                                        itemRef = item.ref,
                                                        scrollOffset = 0,
                                                    )
                                                    onFeedViewModeChange(FeedViewMode.Immersive)
                                                }
                                                BrowseLongPressOutcome.OpenDetails -> openSeries(item)
                                                BrowseLongPressOutcome.Handled -> Unit
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                if (feedListOpen && feedViewMode == FeedViewMode.Immersive) {
                    FeedPickerPopover(
                        anchor = feedPickerAnchor,
                        feeds = enabledFeeds,
                        selectedFeedId = activeFeed.id,
                        sourceFor = state::sourceFor,
                        presetFor = state::presetFor,
                        summaries = state.summaries,
                        canJumpToNewest = timelineState.itemRefs.isNotEmpty() &&
                            timelineModel.savedAnchorSnapshot().resolvedItem() != timelineState.itemRefs.firstOrNull(),
                        onSelect = { feedId ->
                            onFeedListOpenChange(false)
                            viewModel.selectFeed(feedId)
                        },
                        onRefresh = {
                            onFeedListOpenChange(false)
                            timelineModel.refresh()
                        },
                        onJumpToNewest = {
                            onFeedListOpenChange(false)
                            jumpToNewestRequest++
                        },
                        onAddFeed = {
                            onFeedListOpenChange(false)
                            viewModel.showCreateDialog()
                        },
                        onManageFeeds = {
                            onFeedListOpenChange(false)
                            viewModel.showManageDialog()
                        },
                        onDismissRequest = { onFeedListOpenChange(false) },
                    )
                }

                FeedCatalogActionDialogs(
                    dialog = actionState.dialog,
                    viewModel = actionModel,
                    navigator = navigator,
                    snackbarHostState = snackbarHostState,
                )
            }
        }
    }

    when (val dialog = state.dialog) {
        is FeedsViewModel.Dialog.AddFeed -> {
            AddFeedSheet(
                initialSourceId = dialog.sourceId,
                sources = state.listedSources,
                feeds = state.validFeeds,
                offeredPresetsFor = viewModel::offeredPresetsFor,
                cataloguePresetsFor = viewModel::cataloguePresetsFor,
                onSelectPreset = { source, preset ->
                    val turnsOn = state.validFeeds.any {
                        it.sourceId == source.id && it.presetId == preset.id && !it.enabled
                    }
                    viewModel.createFeed(source, preset)
                    if (turnsOn) scope.launch { snackbarHostState.showSnackbar(feedTurnedOnMessage) }
                },
                hasFilters = { state.sourceHasFilters[it.id] == true },
                onSourceOpened = viewModel::checkSource,
                onCreateFilteredFeed = { source ->
                    viewModel.closeDialog()
                    navigator.push(CatalogScreen(source.id, listingQuery = null, addsFeed = true))
                },
                onDismissRequest = viewModel::closeDialog,
            )
        }
        FeedsViewModel.Dialog.ManageFeeds -> {
            ManageFeedsSheet(
                feeds = state.feeds,
                sourceFor = state::sourceFor,
                presetFor = state::presetFor,
                unavailableSource = state::unavailableSource,
                isWithdrawn = state::isWithdrawn,
                onTurnOn = viewModel::turnOn,
                onReorder = viewModel::reorderFeed,
                onToggle = viewModel::toggleFeed,
                onRename = { onRenameFeed(it.id) },
                onRemove = viewModel::removeFeed,
                onRestore = viewModel::restoreFeed,
                onAddFeed = viewModel::showCreateDialog,
                onDismissRequest = viewModel::closeDialog,
            )
        }
        null -> Unit
    }
}
