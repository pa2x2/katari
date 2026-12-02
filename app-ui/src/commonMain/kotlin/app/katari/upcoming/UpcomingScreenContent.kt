package app.katari.upcoming

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Help
import app.katari.icons.materialsymbols.rounded.FilterList
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.NoResults
import app.katari.presentation.kit.layout.FramedContent
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.layout.TwoPanes
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.AppBarScrollBehavior
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.upcoming.components.UpcomingItem
import app.katari.upcoming.components.calendar.Calendar
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.relativeDateText
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import tachiyomi.core.common.Constants
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun UpcomingScreenContent(
    state: UpcomingViewModel.State,
    setSelectedYearMonth: (YearMonth) -> Unit,
    onClickUpcoming: (entry: Entry) -> Unit,
    onClickFilter: () -> Unit,
    hasActiveFilters: Boolean,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val onClickDay: (LocalDate, Int) -> Unit = { date, offset ->
        state.headerIndexes[date]?.let {
            scope.launch {
                listState.animateScrollToItem(it + offset)
            }
        }
    }
    Scaffold(
        topBar = { scrollBehavior ->
            UpcomingToolbar(
                hasFilters = hasActiveFilters,
                onClickFilter = onClickFilter,
                scrollBehavior = scrollBehavior,
            )
        },
        modifier = modifier,
        frame = ScreenFrame.ListDetail,
    ) { paddingValues ->
        val nothing = if (!state.isLoading && state.items.isEmpty()) UpcomingNothing(hasActiveFilters) else null
        if (currentWindowLayout().usesTwoPanes) {
            UpcomingScreenLargeImpl(
                listState = listState,
                items = state.items,
                events = state.events,
                paddingValues = paddingValues,
                selectedYearMonth = state.selectedYearMonth,
                setSelectedYearMonth = setSelectedYearMonth,
                onClickDay = { onClickDay(it, 0) },
                onClickUpcoming = onClickUpcoming,
                nothing = nothing,
            )
        } else {
            UpcomingScreenSmallImpl(
                listState = listState,
                items = state.items,
                events = state.events,
                paddingValues = paddingValues,
                selectedYearMonth = state.selectedYearMonth,
                setSelectedYearMonth = setSelectedYearMonth,
                onClickDay = { onClickDay(it, 1) },
                onClickUpcoming = onClickUpcoming,
                nothing = nothing,
            )
        }
    }
}

@Composable
private fun UpcomingToolbar(
    hasFilters: Boolean,
    onClickFilter: () -> Unit,
    scrollBehavior: AppBarScrollBehavior,
) {
    val navigator = LocalNavigator.currentOrThrow
    val uriHandler = LocalUriHandler.current

    AppBar(
        title = stringResource(MR.strings.label_upcoming),
        navigateUp = navigator::pop,
        scrollBehavior = scrollBehavior,
        actions = {
            AppBarActions(
                listOf(
                    AppBar.Action(
                        title = stringResource(MR.strings.action_filter),
                        icon = MaterialSymbols.Rounded.FilterList,
                        tone = if (hasFilters) ContentTone.Active else ContentTone.Inherit,
                        onClick = onClickFilter,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.upcoming_guide),
                        icon = MaterialSymbols.AutoMirroredRounded.Help,
                        onClick = { uriHandler.openUri(Constants.URL_HELP_UPCOMING) },
                    ),
                ),
            )
        },
    )
}

@Composable
private fun DateHeading(
    date: LocalDate,
    entryCount: Int,
) {
    RowGroupHeader(
        text = relativeDateText(date),
        trailing = { Badge(text = entryCount.toString(), tone = BadgeTone.Primary) },
    )
}

@Composable
private fun UpcomingScreenSmallImpl(
    listState: LazyListState,
    items: List<UpcomingUIModel>,
    events: Map<LocalDate, Int>,
    paddingValues: PaddingValues,
    selectedYearMonth: YearMonth,
    setSelectedYearMonth: (YearMonth) -> Unit,
    onClickDay: (LocalDate) -> Unit,
    onClickUpcoming: (entry: Entry) -> Unit,
    nothing: UpcomingNothing?,
) {
    val positions = remember(items) { upcomingDayPositions(items) }
    RowList(
        fastScroll = true,
        contentPadding = paddingValues,
        state = listState,
    ) {
        item(key = "upcoming-calendar") {
            Calendar(
                selectedYearMonth = selectedYearMonth,
                events = events,
                setSelectedYearMonth = setSelectedYearMonth,
                onClickDay = onClickDay,
            )
        }
        upcomingDays(items = items, positions = positions, onClickUpcoming = onClickUpcoming)
        nothing?.let { item(key = "upcoming-nothing") { NoResults(message = it.message(), reason = it.reason) } }
    }
}

@Composable
private fun UpcomingScreenLargeImpl(
    listState: LazyListState,
    items: List<UpcomingUIModel>,
    events: Map<LocalDate, Int>,
    paddingValues: PaddingValues,
    selectedYearMonth: YearMonth,
    setSelectedYearMonth: (YearMonth) -> Unit,
    onClickDay: (LocalDate) -> Unit,
    onClickUpcoming: (entry: Entry) -> Unit,
    nothing: UpcomingNothing?,
) {
    val positions = remember(items) { upcomingDayPositions(items) }
    TwoPanes(
        modifier = Modifier.padding(paddingValues),
        start = {
            FramedContent {
                Calendar(
                    selectedYearMonth = selectedYearMonth,
                    events = events,
                    setSelectedYearMonth = setSelectedYearMonth,
                    onClickDay = onClickDay,
                )
            }
        },
        end = {
            if (nothing != null) {
                EmptyScreen(message = nothing.message(), reason = nothing.reason)
            } else {
                RowList(fastScroll = true, state = listState) {
                    upcomingDays(items = items, positions = positions, onClickUpcoming = onClickUpcoming)
                }
            }
        },
    )
}

/** One card per release day under its date; the calendar scrolls to a day by the index of its header. */
private fun LazyListScope.upcomingDays(
    items: List<UpcomingUIModel>,
    positions: List<RowGroupPosition?>,
    onClickUpcoming: (entry: Entry) -> Unit,
) {
    itemsIndexed(
        items = items,
        key = { _, item -> "upcoming-${item.hashCode()}" },
        contentType = { _, item ->
            when (item) {
                is UpcomingUIModel.Header -> "header"
                is UpcomingUIModel.Item -> "item"
            }
        },
    ) { index, item ->
        when (item) {
            is UpcomingUIModel.Item -> {
                RowGroupItem(position = positions[index] ?: RowGroupPosition.Alone) {
                    UpcomingItem(
                        upcoming = item.entry,
                        notCheckedReason = item.notCheckedReason,
                        onClick = { onClickUpcoming(item.entry) },
                    )
                }
            }

            is UpcomingUIModel.Header -> {
                DateHeading(
                    date = item.date,
                    entryCount = item.entryCount,
                )
            }
        }
    }
}

private fun upcomingDayPositions(items: List<UpcomingUIModel>) =
    RowGroupPosition.ofRuns(items) { it is UpcomingUIModel.Item }

/** Upcoming has nothing to list: nothing in the library is expected, or the filters hide all that is. */
private class UpcomingNothing(private val filtered: Boolean) {
    val reason = if (filtered) EmptyReason.NoMatch else EmptyReason.Nothing

    @Composable
    fun message() = stringResource(if (filtered) MR.strings.no_results_found else MR.strings.upcoming_nothing_expected)
}
