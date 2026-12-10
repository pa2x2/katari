package app.katari.presentation.kit.navigation

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Search
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.feedback.Tooltip
import app.katari.presentation.kit.field.SearchFieldFrame
import app.katari.presentation.kit.field.rememberQueryTextFieldState
import app.katari.presentation.kit.field.searchFieldTextStyle
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.shortcut.ScreenShortcuts
import app.katari.presentation.kit.shortcut.typingFocus
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.clearFocusOnSoftKeyboardHide
import tachiyomi.presentation.core.util.runOnEnterKeyPressed
import tachiyomi.presentation.core.util.showSoftKeyboard

/**
 * An app bar that turns into a search field. [searchQuery] null shows the normal bar with a search action; any string
 * shows the field, and up then closes the search. [searchEnabled] false hides the search action.
 * [placeholderText] null uses [MR.strings.action_search_hint]. While searching the bar is always compact and holds
 * the query in a rounded field, so it reads as a search box rather than a title. [onClickCloseSearch] null hides the
 * up button while searching, for a screen that is only a search and has nowhere to go back to. [matchCounter], such as
 * "1 of 2", shows in the field for a search that steps through matches; with [onStepMatch] given, Enter steps to the
 * next match and Shift+Enter to the previous one, and the field keeps the cursor for the query to be changed. [overlay]
 * draws the bar over content, as a reader's bar is.
 */
@Composable
fun SearchToolbar(
    searchQuery: String?,
    onChangeSearchQuery: (String?) -> Unit,
    modifier: Modifier = Modifier,
    titleContent: @Composable () -> Unit = {},
    navigateUp: (() -> Unit)? = null,
    searchEnabled: Boolean = true,
    placeholderText: String? = null,
    onSearch: (String) -> Unit = {},
    onClickCloseSearch: (() -> Unit)? = { onChangeSearchQuery(null) },
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: AppBarScrollBehavior? = null,
    large: Boolean = true,
    matchCounter: String? = null,
    onStepMatch: ((forward: Boolean) -> Unit)? = null,
    overlay: Boolean = false,
) {
    val focusRequester = remember { FocusRequester() }
    // With the field already open, the shortcut puts the cursor back in it
    KeyboardShortcutHandler(ScreenShortcuts.Search, enabled = searchEnabled || searchQuery != null) {
        if (searchQuery == null) onChangeSearchQuery("") else focusRequester.requestFocus()
    }

    AppBarLayout(
        modifier = modifier,
        titleContent = {
            if (searchQuery == null) {
                titleContent()
            } else {
                SearchField(
                    searchQuery = searchQuery,
                    onChangeSearchQuery = onChangeSearchQuery,
                    onSearch = onSearch,
                    placeholderText = placeholderText ?: stringResource(MR.strings.action_search_hint),
                    focusRequester = focusRequester,
                    matchCounter = matchCounter,
                    onStepMatch = onStepMatch,
                )
            }
        },
        navigateUp = if (searchQuery == null) navigateUp else onClickCloseSearch,
        navigationIcon = null,
        actions = {
            key("search") {
                if (searchEnabled && searchQuery == null) {
                    val label = stringResource(MR.strings.action_search)
                    Tooltip(label, shortcut = ScreenShortcuts.Search) {
                        IconButton(
                            icon = MaterialSymbols.Rounded.Search,
                            contentDescription = label,
                            onClick = { onChangeSearchQuery("") },
                        )
                    }
                }
            }
            key("actions") { actions() }
        },
        isActionMode = false,
        onCancelActionMode = {},
        containerAlpha = null,
        scrollBehavior = scrollBehavior,
        overlay = overlay,
        large = large && searchQuery == null,
        titleMinWidth = if (searchQuery == null) 0.dp else SearchFieldMinWidth,
    )
}

@Composable
private fun SearchField(
    searchQuery: String,
    onChangeSearchQuery: (String?) -> Unit,
    onSearch: (String) -> Unit,
    placeholderText: String,
    focusRequester: FocusRequester,
    matchCounter: String?,
    onStepMatch: ((forward: Boolean) -> Unit)?,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    fun searchAndClearFocus(byPhysicalKey: Boolean) {
        if (searchQuery.isBlank()) return
        onSearch(searchQuery)
        focusManager.clearFocus()
        keyboardController?.hide()
        // Without a touch, Android hands the focus on to the first item, the back button, which the Enter's key-up or
        // the next Enter would press, so it moves on to the next one. The keyboard's Search key leaves it cleared: under
        // a touch the next item is the field itself, and focusing it would open the keyboard again.
        if (byPhysicalKey) focusManager.moveFocus(FocusDirection.Next)
    }

    val state = rememberQueryTextFieldState(searchQuery, onChangeSearchQuery)

    BasicTextField(
        state = state,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .typingFocus()
            .then(
                if (onStepMatch != null) {
                    Modifier.onPreviewKeyEvent { event ->
                        if (event.key != Key.Enter && event.key != Key.NumPadEnter) return@onPreviewKeyEvent false
                        if (event.type == KeyEventType.KeyDown) onStepMatch(!event.isShiftPressed)
                        true
                    }
                } else {
                    Modifier.runOnEnterKeyPressed { searchAndClearFocus(byPhysicalKey = true) }
                },
            )
            .showSoftKeyboard(remember { searchQuery.isEmpty() })
            .clearFocusOnSoftKeyboardHide(),
        textStyle = searchFieldTextStyle(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { searchAndClearFocus(byPhysicalKey = false) },
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(KatariTheme.colors.onSurface),
        decorator = { innerTextField ->
            SearchFieldFrame(
                query = searchQuery,
                placeholder = placeholderText,
                clearLabel = stringResource(MR.strings.action_reset),
                onClear = {
                    onChangeSearchQuery("")
                    focusRequester.requestFocus()
                },
                modifier = Modifier.padding(end = KatariTheme.spacing.s),
                counter = matchCounter,
                innerTextField = innerTextField,
            )
        },
    )
}

// The field's icon, padding and clear button take 124dp of this, so the query keeps room for about nine characters;
// on a 411dp phone that leaves three of the bar's buttons beside it.
private val SearchFieldMinWidth = 200.dp
