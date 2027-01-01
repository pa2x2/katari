package eu.kanade.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.SelectAll
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.layout.FramedContent
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.SearchAppBar
import app.katari.presentation.kit.navigation.Tab
import app.katari.presentation.kit.navigation.TabRow
import app.katari.presentation.kit.pager.HorizontalPager
import app.katari.presentation.kit.selection.SelectionActions
import app.katari.presentation.kit.shortcut.KeyboardShortcutScope
import app.katari.profiles.ui.switcher.ActiveProfileButton
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.entry.components.EntryBottomActionMenu
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tabs under one bar. With [search] the bar is that search's field, whichever tab is open; without, it shows the
 * screen's title.
 */
@Composable
fun TabbedScreen(
    titleRes: StringResource,
    tabs: List<TabContent>,
    state: PagerState = rememberPagerState { tabs.size },
    search: TabbedScreenSearch? = null,
    navigateUp: (() -> Unit)? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    // One frame for every tab, so the title and tabs keep their place when the tab changes
    frame: ScreenFrame = ScreenFrame.Rows,
    /** Actions of the whole screen, before the open tab's own. */
    screenActions: List<AppBar.AppBarAction> = emptyList(),
) {
    val scope = rememberCoroutineScope()
    val tab = tabs[state.currentPage]
    val selection = tab.selection

    // Leaving a tab ends its selection, as leaving a screen does
    LaunchedEffect(state.currentPage) {
        tabs.forEachIndexed { index, tab -> if (index != state.currentPage) tab.selection?.onClear() }
    }

    Scaffold(
        frame = frame,
        topBar = {
            val actions: @Composable RowScope.() -> Unit = {
                AppBarActions(screenActions + tab.actions)
                ActiveProfileButton()
            }
            if (selection != null && selection.count > 0) {
                AppBar(
                    title = stringResource(titleRes),
                    actionModeCounter = selection.count,
                    onCancelActionMode = selection.onClear,
                    actionModeActions = {
                        AppBarActions(
                            listOf(
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_select_all),
                                    icon = MaterialSymbols.Rounded.SelectAll,
                                    onClick = selection.onSelectAll,
                                ),
                            ),
                        )
                    },
                )
            } else if (search != null) {
                SearchAppBar(
                    title = stringResource(titleRes),
                    searchQuery = search.query,
                    onChangeSearchQuery = search.onQueryChange,
                    placeholderText = search.placeholder,
                    navigateUp = navigateUp,
                    onSearch = search.onSearch,
                    actions = actions,
                )
            } else {
                AppBar(title = stringResource(titleRes), navigateUp = navigateUp, actions = actions)
            }
        },
        bottomBar = {
            if (selection != null) {
                EntryBottomActionMenu(
                    visible = selection.count > 0,
                    actions = selection.actions,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        FramedContent(modifier = Modifier.padding(top = contentPadding.calculateTopPadding())) {
            Column {
                TabRow(modifier = Modifier.zIndex(1f)) {
                    tabs.forEachIndexed { index, tab ->
                        Tab(
                            title = stringResource(tab.titleRes),
                            selected = state.currentPage == index,
                            onClick = { scope.launch { state.animateScrollToPage(index) } },
                            count = tab.badgeNumber,
                        )
                    }
                }

                HorizontalPager(
                    modifier = Modifier.fillMaxSize(),
                    state = state,
                    // A sideways drag would end the selection along with its tab
                    userScrollEnabled = selection == null || selection.count == 0,
                    verticalAlignment = Alignment.Top,
                    handsSwipesOn = true,
                ) { page ->
                    // The pager composes neighbouring pages ahead of showing them
                    KeyboardShortcutScope(active = page == state.currentPage) {
                        tabs[page].content(
                            PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                            snackbarHostState,
                        )
                    }
                }
            }
        }
    }
}

data class TabContent(
    val titleRes: StringResource,
    val badgeNumber: Int? = null,
    val actions: List<AppBar.AppBarAction> = listOf(),
    /** For a tab whose items can be selected. */
    val selection: TabSelection? = null,
    val content: @Composable (contentPadding: PaddingValues, snackbarHostState: SnackbarHostState) -> Unit,
)

/** What is selected in a tab: while [count] is above 0, it takes over the screen's bar and [actions] stand below. */
class TabSelection(
    val count: Int,
    val actions: SelectionActions,
    val onSelectAll: () -> Unit,
    val onClear: () -> Unit,
)

/** The search a [TabbedScreen]'s bar is the field of, as a [SearchAppBar]'s. */
data class TabbedScreenSearch(
    val query: String?,
    val onQueryChange: (String?) -> Unit,
    val placeholder: String,
    val onSearch: (String) -> Unit,
)
