package eu.kanade.presentation.history

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewParameter
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.DeleteSweep
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.NoResults
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.layout.FramedContent
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.itemMotion
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.mascot.PonCut
import app.katari.presentation.kit.mascot.PonPose
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.SearchAppBar
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.selection.SelectableItems
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariPreviewTheme
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.profiles.ui.switcher.ActiveProfileButton
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.filter.FromHiddenSourcesText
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
                if (!state.searchQuery.isNullOrEmpty()) {
                    FramedContent(Modifier.padding(contentPadding)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            NoResults()
                            if (state.fromHiddenSources > 0) FromHiddenSourcesText(state.fromHiddenSources)
                        }
                    }
                } else {
                    EmptyScreen(
                        stringRes = MR.strings.information_no_recent_history,
                        reason = EmptyReason.NothingRecent,
                        modifier = Modifier.padding(contentPadding),
                    ) {
                        if (state.fromHiddenSources > 0) {
                            FromHiddenSourcesText(
                                count = state.fromHiddenSources,
                                modifier = Modifier.padding(top = KatariTheme.spacing.s),
                            )
                        }
                    }
                }
            } else {
                HistoryScreenContent(
                    history = it,
                    showsAll = state.searchQuery.isNullOrEmpty(),
                    fromHiddenSources = state.fromHiddenSources,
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
    history: List<HistoryUiModel>,
    /** The list is all of history, not a search's matches, so its end is where reading here began. */
    showsAll: Boolean,
    fromHiddenSources: Int,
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
    val positions = remember(history) { RowGroupPosition.ofRuns(history) { it is HistoryUiModel.Item } }
    // History has no selection, so a right-click only opens an entry's own menu
    SelectableItems(selection = null) {
        RowList(
            fastScroll = true,
            contentPadding = contentPadding,
        ) {
            itemsIndexed(
                items = history,
                key = { _, item -> item.key },
                contentType = { _, item ->
                    when (item) {
                        is HistoryUiModel.Header -> "header"
                        is HistoryUiModel.Item -> "item"
                    }
                },
            ) { index, item ->
                when (item) {
                    is HistoryUiModel.Header -> {
                        val duration = dayDurations[item.date]?.takeIf { it > 0L }
                        RowGroupHeader(
                            text = relativeDateText(item.date),
                            modifier = Modifier
                                .then(itemMotion())
                                .pressable(onClick = { onClickDay(item.date) }.takeIf { duration != null }),
                            trailing = duration?.let {
                                { Text(formatDuration(it), role = TextRole.Body, tone = ContentTone.Secondary) }
                            },
                        )
                    }
                    is HistoryUiModel.Item -> RowGroupItem(
                        position = positions[index] ?: RowGroupPosition.Alone,
                        modifier = itemMotion(),
                    ) {
                        val historyItem = item.item.historyItem
                        val readOn by produceState<String?>(null, historyItem.history.chapterId, historyItem.readAt) {
                            value = otherReadingDevice(historyItem)
                        }
                        HistoryListItem(
                            item = item.item,
                            readOn = readOn,
                            timeFormatter = timeFormatter,
                            onClickCover = { onClickCover(item.item) },
                            onClickResume = if (canResume(item.item)) {
                                { onClickResume(item.item) }
                            } else {
                                null
                            },
                            onClickDelete = { onClickDelete(item.item) },
                        )
                    }
                }
            }
            if (fromHiddenSources > 0) {
                item(key = "history-from-hidden-sources") {
                    FromHiddenSourcesText(
                        count = fromHiddenSources,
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

sealed class HistoryUiModel {
    abstract val key: String

    data class Header(val date: LocalDate) : HistoryUiModel() {
        override val key: String get() = "history-header-$date"
    }

    data class Item(val item: HistoryUiItem) : HistoryUiModel() {
        override val key: String get() = "history-${item.historyItem.history.id}"
    }
}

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
            syncAction = null,
            otherReadingDevice = { null },
        )
    }
}
