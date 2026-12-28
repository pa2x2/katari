package eu.kanade.presentation.history

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewParameter
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.DeleteSweep
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.NoResults
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.layout.FramedContent
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.itemMotion
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.mascot.PonCut
import app.katari.presentation.kit.mascot.PonPose
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.SearchAppBar
import app.katari.presentation.kit.selection.SelectableItems
import app.katari.presentation.kit.theme.KatariPreviewTheme
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.profiles.ui.switcher.ActiveProfileButton
import eu.kanade.presentation.components.dayDate
import eu.kanade.presentation.filter.HiddenBySourcesScreen
import eu.kanade.presentation.filter.MoreHiddenBySourcesLine
import eu.kanade.presentation.history.components.HistoryListItem
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.presentation.util.rememberTimeFormatter
import eu.kanade.tachiyomi.ui.history.HistoryViewModel
import kotlinx.datetime.LocalDate
import tachiyomi.domain.history.model.HistoryItem
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun HistoryScreen(
    state: HistoryViewModel.State,
    dayDurations: Map<LocalDate, Long>,
    snackbarHostState: SnackbarHostState,
    onSearchQueryChange: (String?) -> Unit,
    onClickDay: (LocalDate) -> Unit,
    onClickCover: (HistoryUiItem) -> Unit,
    canResume: (HistoryUiItem) -> Boolean,
    onClickResume: (HistoryUiItem) -> Unit,
    onClickDelete: (HistoryUiItem) -> Unit,
    onDialogChange: (HistoryViewModel.Dialog?) -> Unit,
    onShowSources: () -> Unit,
    syncAction: AppBar.Action?,
    /** The other device an item was last read on, null when it was this one. */
    otherReadingDevice: suspend (HistoryItem) -> String?,
) {
    Scaffold(
        topBar = {
            SearchAppBar(
                title = stringResource(MR.strings.history),
                searchQuery = state.searchQuery,
                onChangeSearchQuery = onSearchQueryChange,
                placeholderText = stringResource(MR.strings.history_search_hint),
                actions = {
                    AppBarActions(
                        listOfNotNull(
                            syncAction,
                            AppBar.Action(
                                title = stringResource(MR.strings.pref_clear_history),
                                icon = MaterialSymbols.Rounded.DeleteSweep,
                                onClick = {
                                    onDialogChange(HistoryViewModel.Dialog.DeleteAll)
                                },
                            ),
                        ),
                    )
                    ActiveProfileButton()
                },
            )
        },
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        state.list.let {
            if (it == null) {
                LoadingScreen(Modifier.padding(contentPadding))
            } else if (it.isEmpty()) {
                when {
                    state.fromHiddenSources > 0 -> HiddenBySourcesScreen(
                        count = state.fromHiddenSources,
                        onShowSources = onShowSources,
                        modifier = Modifier.padding(contentPadding),
                    )
                    !state.searchQuery.isNullOrEmpty() ->
                        FramedContent(Modifier.padding(contentPadding)) { NoResults() }
                    else -> EmptyScreen(
                        stringRes = MR.strings.information_no_recent_history,
                        reason = EmptyReason.NothingRecent,
                        modifier = Modifier.padding(contentPadding),
                    )
                }
            } else {
                HistoryScreenContent(
                    history = it,
                    showsAll = state.searchQuery.isNullOrEmpty(),
                    fromHiddenSources = state.fromHiddenSources,
                    onShowSources = onShowSources,
                    dayDurations = dayDurations,
                    contentPadding = contentPadding,
                    onClickDay = onClickDay,
                    onClickCover = onClickCover,
                    canResume = canResume,
                    onClickResume = onClickResume,
                    onClickDelete = onClickDelete,
                    otherReadingDevice = otherReadingDevice,
                )
            }
        }
    }
}

@Composable
private fun HistoryScreenContent(
    history: List<HistoryDay>,
    /** The list is all of history, not a search's matches, so its end is where reading here began. */
    showsAll: Boolean,
    fromHiddenSources: Int,
    onShowSources: () -> Unit,
    dayDurations: Map<LocalDate, Long>,
    contentPadding: PaddingValues,
    onClickDay: (LocalDate) -> Unit,
    onClickCover: (HistoryUiItem) -> Unit,
    canResume: (HistoryUiItem) -> Boolean,
    onClickResume: (HistoryUiItem) -> Unit,
    onClickDelete: (HistoryUiItem) -> Unit,
    otherReadingDevice: suspend (HistoryItem) -> String?,
) {
    val formatDuration = rememberStatisticsDurationFormatter()
    val timeFormatter = rememberTimeFormatter()
    // History has no selection, so a right-click only opens an entry's own menu
    SelectableItems(selection = null) {
        RowList(
            fastScroll = true,
            contentPadding = contentPadding,
        ) {
            history.forEach { day ->
                val duration = dayDurations[day.date]?.takeIf { it > 0L }
                rowsOfDay(
                    key = "history-${day.date}",
                    rows = day.items,
                    rowKey = { "history-${it.historyItem.history.id}" },
                    date = { dayDate(day.date, total = duration?.let(formatDuration)) },
                    onClickDate = { onClickDay(day.date) }.takeIf { duration != null },
                ) { item ->
                    val historyItem = item.historyItem
                    val readOn by produceState<String?>(null, historyItem.history.chapterId, historyItem.readAt) {
                        value = otherReadingDevice(historyItem)
                    }
                    HistoryListItem(
                        item = item,
                        readOn = readOn,
                        timeFormatter = timeFormatter,
                        onClickCover = { onClickCover(item) },
                        onClickResume = if (canResume(item)) {
                            { onClickResume(item) }
                        } else {
                            null
                        },
                        onClickDelete = { onClickDelete(item) },
                    )
                }
            }
            if (fromHiddenSources > 0) {
                item(key = "history-from-hidden-sources") {
                    MoreHiddenBySourcesLine(
                        count = fromHiddenSources,
                        onShowSources = onShowSources,
                        modifier = itemMotion()
                            .padding(horizontal = KatariTheme.spacing.contentInset, vertical = KatariTheme.spacing.s),
                    )
                }
            }
            if (showsAll) {
                item(key = "history-start") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = KatariTheme.spacing.l).then(itemMotion()),
                    ) {
                        Pon(PonPose.Read, PonCut.SmallBust)
                    }
                }
            }
        }
    }
}

/** What was last read or watched on [date], newest first. */
data class HistoryDay(val date: LocalDate, val items: List<HistoryUiItem>)

@PreviewLightDark
@Composable
internal fun HistoryScreenPreviews(
    @PreviewParameter(HistoryViewModelStateProvider::class)
    historyState: HistoryViewModel.State,
) {
    KatariPreviewTheme {
        HistoryScreen(
            state = historyState,
            dayDurations = emptyMap(),
            snackbarHostState = SnackbarHostState(),
            onSearchQueryChange = {},
            onClickDay = {},
            onClickCover = {},
            canResume = { true },
            onClickResume = {},
            onClickDelete = {},
            onDialogChange = {},
            onShowSources = {},
            syncAction = null,
            otherReadingDevice = { null },
        )
    }
}
