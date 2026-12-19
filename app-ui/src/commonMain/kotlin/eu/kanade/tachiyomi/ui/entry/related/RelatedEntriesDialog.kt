package eu.kanade.tachiyomi.ui.entry.related

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.coverlayout.CoverLayoutButton
import app.katari.coverlayout.SourceCoverLayoutSettings
import app.katari.coverlayout.collectSourceLayout
import app.katari.coverlayout.rememberSourceCoverSizing
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.AccountCircle
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemContent
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.refresh.PullRefresh
import app.katari.presentation.kit.refresh.RefreshButton
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import eu.kanade.presentation.browse.components.catalogShowsTypeBadge
import eu.kanade.presentation.util.rememberSourceErrorPresentation
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.source.entry.supportedEntryTypes
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun RelatedEntriesDialog(
    viewModel: RelatedEntriesViewModel,
    source: UnifiedSource?,
    sourceId: Long,
    sourceName: String,
    onDismissRequest: () -> Unit,
    onEntryClick: (Entry) -> Unit,
) {
    val errors = rememberSourceErrorPresentation(sourceId, onSignedIn = viewModel::retry)
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.load()
    }
    val layout by collectSourceLayout(viewModel.sourcePreferences, sourceId)
    val sizing = rememberSourceCoverSizing(viewModel.sourcePreferences, sourceId, layout)
    val showsTypeBadge = catalogShowsTypeBadge(source?.supportedEntryTypes(), viewModel.typeBadges)

    // A sheet capped below the window's height; the grid fills it, so loading and empty states keep its size.
    Sheet(onDismissRequest = onDismissRequest, frame = ScreenFrame.Covers, capHeight = true) {
        Column {
            // Loading, error and empty states offer their own retry in the body.
            val results = (state as? RelatedEntriesViewModel.State.Success)?.takeIf { it.groups.isNotEmpty() }
            SheetHeader(
                title = stringResource(MR.strings.related_entries),
                actions = results?.let { success ->
                    {
                        CoverLayoutButton(displayMode = layout.displayMode) {
                            SourceCoverLayoutSettings(
                                preferences = viewModel.sourcePreferences,
                                sourceId = sourceId,
                                sourceName = sourceName,
                                layout = layout,
                                sizing = sizing,
                            )
                        }
                        RefreshButton(onClick = viewModel::refresh, enabled = !success.isRefreshing)
                    }
                },
            )
            // Loading and problems hold the sheet's height; results take only what they need, so a few covers don't sit
            // in an empty panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            ) {
                when (val currentState = state) {
                    RelatedEntriesViewModel.State.Idle,
                    RelatedEntriesViewModel.State.Loading,
                    -> LoadingScreen(Modifier.fillMaxSize())

                    is RelatedEntriesViewModel.State.Error -> ProblemContent(
                        message = errors.message(currentState.throwable),
                        modifier = Modifier.fillMaxSize(),
                        actions = listOfNotNull(
                            errors.signIn(currentState.throwable)?.let {
                                ProblemAction(
                                    label = stringResource(MR.strings.action_sign_in),
                                    icon = MaterialSymbols.Rounded.AccountCircle,
                                    onClick = it,
                                )
                            },
                            ProblemAction(
                                label = stringResource(MR.strings.action_retry),
                                icon = MaterialSymbols.Rounded.Refresh,
                                onClick = viewModel::retry,
                            ),
                        ),
                    )

                    is RelatedEntriesViewModel.State.Unavailable -> EmptyScreen(
                        message = stringResource(MR.strings.no_results_found),
                        modifier = Modifier.fillMaxSize(),
                        reason = EmptyReason.NoMatch,
                        actions = listOf(
                            EmptyScreenAction(
                                stringRes = MR.strings.action_retry,
                                icon = MaterialSymbols.Rounded.Refresh,
                                onClick = viewModel::retry,
                            ),
                        ),
                    )

                    is RelatedEntriesViewModel.State.Success -> {
                        if (currentState.groups.isEmpty()) {
                            EmptyScreen(
                                message = stringResource(MR.strings.no_results_found),
                                modifier = Modifier.fillMaxSize(),
                                reason = EmptyReason.NoMatch,
                                actions = listOf(
                                    EmptyScreenAction(
                                        stringRes = MR.strings.action_retry,
                                        icon = MaterialSymbols.Rounded.Refresh,
                                        onClick = viewModel::retry,
                                    ),
                                ),
                            )
                        } else {
                            PullRefresh(
                                refreshing = currentState.isRefreshing,
                                enabled = !currentState.isRefreshing,
                                onRefresh = viewModel::refresh,
                            ) {
                                if (currentState.isGrouped) {
                                    RelatedEntryShelves(
                                        groups = currentState.groups,
                                        sizing = sizing,
                                        sourceItemOrientation = currentState.sourceItemOrientation,
                                        showsTypeBadge = showsTypeBadge,
                                        entryState = viewModel::getEntryState,
                                        onEntryClick = onEntryClick,
                                    )
                                } else {
                                    RelatedEntryGrid(
                                        entries = currentState.groups.single().entries,
                                        displayMode = layout.displayMode,
                                        sizing = sizing,
                                        sourceItemOrientation = currentState.sourceItemOrientation,
                                        showsTypeBadge = showsTypeBadge,
                                        entryState = viewModel::getEntryState,
                                        onEntryClick = onEntryClick,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
