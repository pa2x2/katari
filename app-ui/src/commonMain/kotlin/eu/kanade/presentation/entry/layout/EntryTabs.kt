package eu.kanade.presentation.entry.layout

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.layout.CollapsingHeaderPages
import app.katari.presentation.kit.layout.CollapsingHeaderState
import app.katari.presentation.kit.layout.FramedColumnScope
import app.katari.presentation.kit.layout.rememberCollapsingHeaderState
import app.katari.presentation.kit.navigation.Tab
import app.katari.presentation.kit.navigation.TabRow
import dev.icerock.moko.resources.StringResource
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

enum class EntryTab { Chapters, About }

/** Which of an entry's tabs is open and how far each of them and the header above them is scrolled. */
@Stable
class EntryTabsState internal constructor(
    val tabs: List<EntryTab>,
    internal val pager: PagerState,
    internal val header: CollapsingHeaderState,
    internal val chapters: LazyListState,
    internal val about: ScrollState,
) {
    val current: EntryTab
        get() = tabs[pager.currentPage.coerceAtMost(tabs.lastIndex)]

    /** How far the header has scrolled away. */
    val headerCollapsedPx: Float
        get() = header.collapsedPx

    /** How far the chapters reach below the window while the header still shows. */
    val chaptersHiddenBelowPx: Float
        get() = header.remainingPx

    internal suspend fun open(tab: EntryTab) = pager.animateScrollToPage(tabs.indexOf(tab))

    /** Opens the chapters and runs [scroll], which moves their list, with the header out of its way. */
    suspend fun scrollChapters(scroll: suspend LazyListState.() -> Unit) = coroutineScope {
        if (current != EntryTab.Chapters) open(EntryTab.Chapters)
        launch { header.collapse() }
        chapters.scroll()
    }

    internal fun scrollOf(page: Int): ScrollableState = when (tabs[page]) {
        EntryTab.Chapters -> chapters
        EntryTab.About -> about
    }
}

/** An entry without a [hasChapters] list has only its About tab. [chapters] is the chapter list's own scroll. */
@Composable
fun rememberEntryTabsState(hasChapters: Boolean, initial: EntryTab, chapters: LazyListState): EntryTabsState {
    val tabs = remember(hasChapters) { if (hasChapters) EntryTab.entries else listOf(EntryTab.About) }
    val pager = rememberPagerState(initialPage = tabs.indexOf(initial).coerceAtLeast(0)) { tabs.size }
    val header = rememberCollapsingHeaderState()
    val about = rememberScrollState()
    return remember(tabs, pager, header, chapters, about) { EntryTabsState(tabs, pager, header, chapters, about) }
}

/** An entry in a window one pane wide: its header, then its chapters and what it is about as tabs. */
@Composable
internal fun EntryTabs(
    state: EntryTabsState,
    chaptersTitle: StringResource,
    selecting: Boolean,
    onEndSelection: () -> Unit,
    topPadding: Dp,
    bottomPadding: Dp,
    header: @Composable FramedColumnScope.() -> Unit,
    chapters: @Composable () -> Unit,
    about: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    CollapsingHeaderPages(
        state = state.header,
        pagerState = state.pager,
        pageScroll = state::scrollOf,
        topPadding = topPadding,
        bottomPadding = bottomPadding,
        header = header,
        tabs = {
            if (state.tabs.size > 1) {
                TabRow {
                    state.tabs.forEach { tab ->
                        Tab(
                            title = stringResource(
                                when (tab) {
                                    EntryTab.Chapters -> chaptersTitle
                                    EntryTab.About -> MR.strings.pref_category_about
                                },
                            ),
                            selected = state.current == tab,
                            onClick = {
                                if (tab != EntryTab.Chapters) onEndSelection()
                                scope.launch { state.open(tab) }
                            },
                        )
                    }
                }
            }
        },
        modifier = modifier,
        // A selection's rows and actions stay together: only its tab, which ends it, leaves the chapters
        userScrollEnabled = !selecting,
    ) { page ->
        when (state.tabs[page]) {
            EntryTab.Chapters -> chapters()
            EntryTab.About -> about()
        }
    }
}
