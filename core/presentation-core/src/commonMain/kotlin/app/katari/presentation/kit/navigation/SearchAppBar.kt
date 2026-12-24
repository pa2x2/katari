package app.katari.presentation.kit.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.shortcut.ScreenShortcuts

/**
 * The bar of a screen that exists to be searched, such as Library, History, Browse or a source's catalog: a search
 * field stands in the title's place and keeps its room beside the actions, which fold into ⋮ to leave it. [title] names
 * the screen to its window.
 *
 * [searchQuery] null leaves the field waiting on [placeholderText], such as "Search library · 248". A touch or click on
 * it, or the search shortcut, opens the search with an empty query, and typing in it opens it with what is typed; the
 * focus alone doesn't, so focus moving through the bar, such as by Tab, leaves the screen as it is. Closing the search,
 * by setting [searchQuery] to null, takes the focus away again. While it is open, up and back close it on a screen
 * without [navigateUp] of its own, and Esc clears the query, then closes the search. Enter, or the keyboard's search
 * key, runs [onSearch].
 */
@Composable
fun SearchAppBar(
    title: String,
    searchQuery: String?,
    onChangeSearchQuery: (String?) -> Unit,
    placeholderText: String,
    modifier: Modifier = Modifier,
    navigateUp: (() -> Unit)? = null,
    onSearch: (String) -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val open = searchQuery != null
    val currentOpen by rememberUpdatedState(open)
    val currentOnChangeSearchQuery by rememberUpdatedState(onChangeSearchQuery)
    val openSearch: () -> Unit = {
        if (!currentOpen) currentOnChangeSearchQuery("")
        focusRequester.requestFocus()
    }
    KeyboardShortcutHandler(ScreenShortcuts.Search, onTrigger = openSearch)
    LaunchedEffect(open) {
        if (!open && focused) focusManager.clearFocus()
    }
    val closeSearch = { onChangeSearchQuery(null) }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = open && navigateUp == null,
        onBackCompleted = closeSearch,
    )

    AppBarLayout(
        modifier = modifier,
        titleContent = {
            ReportAppBarTitle(title)
            AppBarSearchField(
                query = searchQuery.orEmpty(),
                onQueryChange = onChangeSearchQuery,
                onSearch = onSearch,
                placeholder = placeholderText,
                focusRequester = focusRequester,
                shortcut = ScreenShortcuts.Search,
                modifier = Modifier
                    .onFocusChanged { focused = it.isFocused }
                    // Seen on its way to the field. The back arrow an open search brings moves the field, from under a
                    // press near its start too, which the field then wouldn't take as a click to put the cursor in it.
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(pass = PointerEventPass.Initial)
                            if (!currentOpen) openSearch()
                        }
                    }
                    // Taken before the window's Esc, which goes back
                    .onPreviewKeyEvent { event ->
                        if (event.key != Key.Escape || searchQuery == null) return@onPreviewKeyEvent false
                        if (event.type == KeyEventType.KeyDown) {
                            onChangeSearchQuery(if (searchQuery.isEmpty()) null else "")
                        }
                        true
                    },
            )
        },
        navigateUp = navigateUp ?: closeSearch.takeIf { open },
        navigationIcon = null,
        actions = actions,
        isActionMode = false,
        onCancelActionMode = {},
        containerAlpha = null,
        titleMinWidth = SearchFieldMinWidth,
    )
}
