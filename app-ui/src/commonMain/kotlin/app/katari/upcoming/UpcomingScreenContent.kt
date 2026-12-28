package app.katari.upcoming

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Help
import app.katari.icons.materialsymbols.rounded.FilterList
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.NoResults
import app.katari.presentation.kit.layout.FramedContent
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.RowListScope
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.layout.TwoPanes
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.upcoming.components.UpcomingItem
import app.katari.upcoming.components.calendar.Calendar
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.dayDate
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import tachiyomi.core.common.Constants
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun UpcomingScreenContent(
    state: UpcomingViewModel.State,
    setSelectedYearMonth: (YearMonth) -> Unit,
    onClickUpcoming: (entryId: Long) -> Unit,
    onClickFilter: () -> Unit,
    hasActiveFilters: Boolean,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val onClickDay: (LocalDate, Int) -> Unit = { date, offset ->
        state.days.dateIndex(date)?.let {
            scope.launch {
                listState.animateScrollToItem(it + offset)
            }
        }
    }
    Scaffold(
        topBar = {
            UpcomingToolbar(
                hasFilters = hasActiveFilters,
                onClickFilter = onClickFilter,
            )
        },
        modifier = modifier,
        frame = ScreenFrame.ListDetail,
    ) { paddingValues ->
        val nothing = if (!state.isLoading && state.days.isEmpty()) UpcomingNothing(hasActiveFilters) else null
        if (currentWindowLayout().usesTwoPanes) {
            UpcomingScreenLargeImpl(
                listState = listState,
                days = state.days,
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
                days = state.days,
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
) {
    val navigator = LocalNavigator.currentOrThrow
    val uriHandler = LocalUriHandler.current

    AppBar(
        title = stringResource(MR.strings.label_upcoming),
        navigateUp = navigator::pop,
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
private fun UpcomingScreenSmallImpl(
    listState: LazyListState,
    days: List<UpcomingDay>,
    paddingValues: PaddingValues,
    selectedYearMonth: YearMonth,
    setSelectedYearMonth: (YearMonth) -> Unit,
    onClickDay: (LocalDate) -> Unit,
    onClickUpcoming: (entryId: Long) -> Unit,
    nothing: UpcomingNothing?,
) {
    val events = remember(days) { days.associate { it.date to it.titles.size } }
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
        upcomingDays(days, onClickUpcoming)
        nothing?.let { item(key = "upcoming-nothing") { NoResults(message = it.message(), reason = it.reason) } }
    }
}

@Composable
private fun UpcomingScreenLargeImpl(
    listState: LazyListState,
    days: List<UpcomingDay>,
    paddingValues: PaddingValues,
    selectedYearMonth: YearMonth,
    setSelectedYearMonth: (YearMonth) -> Unit,
    onClickDay: (LocalDate) -> Unit,
    onClickUpcoming: (entryId: Long) -> Unit,
    nothing: UpcomingNothing?,
) {
    val events = remember(days) { days.associate { it.date to it.titles.size } }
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
                    upcomingDays(days, onClickUpcoming)
                }
            }
        },
    )
}

private fun RowListScope.upcomingDays(days: List<UpcomingDay>, onClickUpcoming: (entryId: Long) -> Unit) {
    days.forEach { day ->
        rowsOfDay(
            key = "upcoming-${day.date}",
            rows = day.titles,
            rowKey = { "upcoming-${it.release.item.entry.id}" },
            date = { dayDate(day.date) },
        ) { title ->
            UpcomingItem(
                upcoming = title.release.item,
                notCheckedReason = title.notCheckedReason,
                onClick = { onClickUpcoming(title.release.item.entry.id) },
            )
        }
    }
}

/** The place of [date]'s own item among those [upcomingDays] adds. */
private fun List<UpcomingDay>.dateIndex(date: LocalDate): Int? {
    val day = indexOfFirst { it.date == date }.takeIf { it >= 0 } ?: return null
    return take(day).sumOf { 1 + it.titles.size }
}

/** Upcoming has nothing to list: nothing in the library is expected, or the filters hide all that is. */
private class UpcomingNothing(private val filtered: Boolean) {
    val reason = if (filtered) EmptyReason.NoMatch else EmptyReason.Nothing

    @Composable
    fun message() = stringResource(if (filtered) MR.strings.no_results_found else MR.strings.upcoming_nothing_expected)
}
