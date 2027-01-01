package app.katari.sourcemigration.review

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.katari.entry.interactions.migration.EntryMigrationSubject
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ArrowForward
import app.katari.icons.materialsymbols.rounded.EditOff
import app.katari.icons.materialsymbols.rounded.PlayArrow
import app.katari.icons.materialsymbols.rounded.Search
import app.katari.icons.materialsymbols.roundedfilled.Pause
import app.katari.presentation.kit.button.FloatingActionButton
import app.katari.presentation.kit.button.shouldExpandFAB
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.ProblemContent
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.sourcemigration.review.components.SourceMigrationDiscardDialog
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import app.katari.sourcemigration.session.model.SourceMigrationSessionStage
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.migration.search.MigrateSearchScreen
import eu.kanade.tachiyomi.ui.browse.migration.search.MigrationMatchReceiver
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

class SourceMigrationReviewScreen(
    private val sessionId: SourceMigrationSessionId,
) : Screen(), MigrationMatchReceiver {

    private var receivedMatch: ReceivedMatch? = null

    override fun receiveMatch(current: Long, target: Long) {
        receivedMatch = ReceivedMatch(sourceEntryId = current, targetEntryId = target)
    }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val lifecycleOwner = LocalLifecycleOwner.current
        val viewModel = assistedMetroViewModel<SourceMigrationReviewViewModel, SourceMigrationReviewViewModel.Factory> {
            create(sessionId)
        }
        val state by viewModel.state.collectAsState()
        val session = state.session
        val extensionName = session?.extensionName
        val discoveryActive = session?.stage in DISCOVERY_STAGES
        val preparationActive = session?.stage in PREPARATION_STAGES
        val lazyListState = rememberLazyListState()
        var candidateItemId by rememberSaveable { mutableStateOf<Long?>(null) }
        var showDiscardDialog by rememberSaveable { mutableStateOf(false) }

        DisposableEffect(lifecycleOwner, sessionId) {
            var visible = false
            fun show() {
                if (visible) return
                visible = true
                viewModel.shown()
            }
            fun hide() {
                if (!visible) return
                visible = false
                viewModel.hidden()
            }

            val observer = object : DefaultLifecycleObserver {
                override fun onResume(owner: LifecycleOwner) = show()
                override fun onPause(owner: LifecycleOwner) = hide()
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) show()
            onDispose {
                hide()
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        LaunchedEffect(state.discardCompleted) {
            if (state.discardCompleted) navigator.pop()
        }

        LaunchedEffect(session?.stage) {
            when (session?.stage) {
                SourceMigrationSessionStage.DRAFT -> viewModel.startDiscovery()
                SourceMigrationSessionStage.COMPLETED -> if (!session.opensReview) navigator.pop()
                else -> Unit
            }
        }

        Scaffold(
            topBar = {
                AppBar(
                    title = when {
                        extensionName != null -> stringResource(MR.strings.series_moved_title, extensionName)
                        discoveryActive -> stringResource(MR.strings.sourceMigration_findingReplacements)
                        else -> stringResource(MR.strings.sourceMigrationReview_title)
                    },
                    subtitle = session?.takeIf { extensionName == null }?.let {
                        val entries = pluralStringResource(
                            MR.plurals.entries_selected_to_move,
                            count = it.items.size,
                            it.items.size,
                        )
                        joinToLine(state.originSourceName, entries)
                    },
                    navigateUp = navigator::pop,
                    actions = {
                        val actions = buildList {
                            when (session?.stage) {
                                SourceMigrationSessionStage.DISCOVERY_QUEUED,
                                SourceMigrationSessionStage.DISCOVERING,
                                -> add(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.action_pause),
                                        icon = MaterialSymbols.RoundedFilled.Pause,
                                        onClick = viewModel::pauseDiscovery,
                                    ),
                                )
                                SourceMigrationSessionStage.DISCOVERY_PAUSED -> add(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.action_resume),
                                        icon = MaterialSymbols.Rounded.PlayArrow,
                                        onClick = viewModel::resumeDiscovery,
                                    ),
                                )
                                SourceMigrationSessionStage.EXECUTION_QUEUED,
                                SourceMigrationSessionStage.EXECUTING,
                                -> add(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.action_pause),
                                        icon = MaterialSymbols.RoundedFilled.Pause,
                                        onClick = viewModel::pauseExecution,
                                    ),
                                )
                                SourceMigrationSessionStage.EXECUTION_PAUSED -> add(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.action_resume),
                                        icon = MaterialSymbols.Rounded.PlayArrow,
                                        onClick = viewModel::resumeExecution,
                                    ),
                                )
                                else -> Unit
                            }
                            if (
                                session?.stage == SourceMigrationSessionStage.REVIEW_REQUIRED &&
                                state.unresolvedCount > 0
                            ) {
                                add(
                                    AppBar.OverflowAction(
                                        title = stringResource(MR.strings.sourceMigrationReview_searchUnresolved),
                                        onClick = viewModel::retryUnresolved,
                                        icon = MaterialSymbols.Rounded.Search,
                                    ),
                                )
                            }
                            if (preparationActive) {
                                add(
                                    AppBar.OverflowAction(
                                        title = stringResource(MR.strings.sourceMigrationReview_discardAction),
                                        onClick = { showDiscardDialog = true },
                                        icon = MaterialSymbols.Rounded.EditOff,
                                    ),
                                )
                            }
                        }
                        AppBarActions(actions)
                    },
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    label = stringResource(
                        MR.strings.sourceMigrationReview_migrateCount,
                        session?.includedReadyCount ?: 0,
                    ),
                    icon = MaterialSymbols.AutoMirroredRounded.ArrowForward,
                    onClick = viewModel::startExecution,
                    expanded = lazyListState.shouldExpandFAB(),
                    visible = session?.stage == SourceMigrationSessionStage.REVIEW_REQUIRED &&
                        session.includedReadyCount > 0,
                )
            },
        ) { contentPadding ->
            when {
                !state.isLoaded -> LoadingScreen()
                session == null -> ProblemContent(
                    message = stringResource(MR.strings.internal_error),
                    actions = emptyList(),
                )
                else -> SourceMigrationReviewContent(
                    state = state,
                    lazyListState = lazyListState,
                    contentPadding = contentPadding,
                    onFilterChange = viewModel::setFilter,
                    onIncludedChange = viewModel::setIncluded,
                    onToggleGroup = viewModel::toggleGroup,
                    onTargetClick = { sourceEntryId -> candidateItemId = sourceEntryId },
                    onSourceDetailsClick = { entryId ->
                        navigator.push(EntryScreen(entryId, bypassMerge = true))
                    },
                    onTargetDetailsClick = { entryId ->
                        navigator.push(EntryScreen(entryId, fromSource = true))
                    },
                )
            }
        }

        val candidateItem = session?.items?.firstOrNull { item -> item.sourceEntryId == candidateItemId }
        candidateItem?.let { item ->
            SourceMigrationCandidateSheet(
                sessionId = sessionId,
                item = item,
                match = receivedMatch?.takeIf { it.sourceEntryId == item.sourceEntryId },
                onMatchTaken = { receivedMatch = null },
                onSearchManually = {
                    navigator.push(
                        MigrateSearchScreen(
                            subject = EntryMigrationSubject(session.profileId, item.sourceEntryId),
                            sourceIds = session.targetSourceIds,
                        ),
                    )
                },
                onDismissRequest = { candidateItemId = null },
            )
        }

        if (showDiscardDialog) {
            SourceMigrationDiscardDialog(
                onDismissRequest = { showDiscardDialog = false },
                onConfirm = {
                    showDiscardDialog = false
                    viewModel.discardPreparation()
                },
            )
        }
    }
}

private val DISCOVERY_STAGES = setOf(
    SourceMigrationSessionStage.DISCOVERY_QUEUED,
    SourceMigrationSessionStage.DISCOVERING,
    SourceMigrationSessionStage.DISCOVERY_PAUSED,
)

private val PREPARATION_STAGES = DISCOVERY_STAGES + setOf(
    SourceMigrationSessionStage.DRAFT,
    SourceMigrationSessionStage.REVIEW_REQUIRED,
)
