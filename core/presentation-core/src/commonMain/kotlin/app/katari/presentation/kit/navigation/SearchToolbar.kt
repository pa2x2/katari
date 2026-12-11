package app.katari.presentation.kit.navigation

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Search
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.shortcut.ScreenShortcuts
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * An app bar that turns into a search field. [searchQuery] null shows the normal bar; any string shows the field, and
 * up then closes the search. The screen opens it with a [searchAppBarAction] among its actions, which folds into ⋮
 * like any other. [placeholderText] null uses [MR.strings.action_search_hint]. While searching the bar holds the query
 * in a rounded field, so it reads as a search box rather than a title. [onClickCloseSearch] null hides the up button
 * while searching, for a screen that is only a search and has nowhere to go back to. [matchCounter], such as "1 of 2",
 * shows in the field for a search that steps through matches; with [onStepMatch] given, Enter steps to the next match
 * and Shift+Enter to the previous one, and the field keeps the cursor for the query to be changed. [overlay] draws the
 * bar over content, as a reader's bar is.
 *
 * A screen that exists to be searched shows its field all the time instead, in a [SearchAppBar].
 */
@Composable
fun SearchToolbar(
    searchQuery: String?,
    onChangeSearchQuery: (String?) -> Unit,
    modifier: Modifier = Modifier,
    titleContent: @Composable () -> Unit = {},
    navigateUp: (() -> Unit)? = null,
    placeholderText: String? = null,
    onSearch: (String) -> Unit = {},
    onClickCloseSearch: (() -> Unit)? = { onChangeSearchQuery(null) },
    actions: @Composable RowScope.() -> Unit = {},
    matchCounter: String? = null,
    onStepMatch: ((forward: Boolean) -> Unit)? = null,
    overlay: Boolean = false,
) {
    val focusRequester = remember { FocusRequester() }
    // With the field already open, the shortcut puts the cursor back in it; before, it is the search action's
    KeyboardShortcutHandler(ScreenShortcuts.Search, enabled = searchQuery != null) { focusRequester.requestFocus() }

    AppBarLayout(
        modifier = modifier,
        titleContent = {
            if (searchQuery == null) {
                titleContent()
            } else {
                AppBarSearchField(
                    query = searchQuery,
                    onQueryChange = onChangeSearchQuery,
                    onSearch = onSearch,
                    placeholder = placeholderText ?: stringResource(MR.strings.action_search_hint),
                    focusRequester = focusRequester,
                    focusesAtOnce = searchQuery.isEmpty(),
                    matchCounter = matchCounter,
                    onStepMatch = onStepMatch,
                )
            }
        },
        navigateUp = if (searchQuery == null) navigateUp else onClickCloseSearch,
        navigationIcon = null,
        actions = actions,
        isActionMode = false,
        onCancelActionMode = {},
        containerAlpha = null,
        overlay = overlay,
        titleMinWidth = if (searchQuery == null) 0.dp else SearchFieldMinWidth,
    )
}

/** The action that opens a [SearchToolbar]'s field, by its button or the search shortcut. */
@Composable
fun searchAppBarAction(onClick: () -> Unit): AppBar.Action = AppBar.Action(
    title = stringResource(MR.strings.action_search),
    icon = MaterialSymbols.Rounded.Search,
    onClick = onClick,
    shortcut = ScreenShortcuts.Search,
)
