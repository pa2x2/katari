package eu.kanade.presentation.more.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.SearchToolbar
import app.katari.presentation.kit.navigation.searchAppBarAction
import app.katari.presentation.kit.window.currentWindowLayout
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.SettingsSearchResults
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The bars around a settings page's [content]. A page settings search finds rows on can be searched from its bar too:
 * while something is typed, the settings that match take the content's place, this page's first. Beside the settings
 * list, whose own field is always there, the bar offers no search, but one that is open stays when the window widens.
 */
@Composable
internal fun SettingsPageScaffold(
    titleContent: @Composable () -> Unit,
    navigateUp: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val page = LocalPageHighlights.current?.page as? SearchableSettings
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    val searching by remember { derivedStateOf { !query.isNullOrEmpty() } }
    val offersSearch = page != null && !currentWindowLayout().usesTwoPanes
    // Keeps where the page was scrolled to while the results stand in its place
    val pageState = rememberSaveableStateHolder()
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = query != null,
        onBackCompleted = { query = null },
    )

    Scaffold(
        topBar = {
            SearchToolbar(
                searchQuery = query,
                onChangeSearchQuery = { query = it },
                titleContent = titleContent,
                navigateUp = navigateUp,
                placeholderText = stringResource(MR.strings.action_search_settings),
                actions = {
                    if (query == null) {
                        if (offersSearch) AppBarActions(listOf(searchAppBarAction { query = "" }))
                        actions()
                    }
                },
            )
        },
        bottomBar = bottomBar,
    ) { contentPadding ->
        if (page != null && searching) {
            val navigator = LocalNavigator.currentOrThrow
            SettingsSearchResults(
                searchKey = { query.orEmpty() },
                contentPadding = contentPadding,
                onOpenPage = { if (it === page) query = null else navigator.push(it) },
                openPage = page,
            )
        } else {
            pageState.SaveableStateProvider(PAGE_STATE_KEY) { content(contentPadding) }
        }
    }
}

private const val PAGE_STATE_KEY = "page"
