package app.katari.presentation.kit.field

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import app.katari.presentation.kit.focus.upAndDownLeave
import app.katari.presentation.kit.shortcut.KeyboardShortcut
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.shortcut.LocalKeyboardShortcuts
import app.katari.presentation.kit.shortcut.ScreenShortcuts
import app.katari.presentation.kit.shortcut.typingFocus
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A search field for filtering a list or picker, drawn like the search field of a SearchToolbar. [searchShortcut] makes
 * it the field the screen's search shortcut focuses, shown at its end while it is empty, and Esc clears what is typed:
 * for the field that heads a screen's list, such as Settings'. In an app bar the field is a `SearchAppBar`'s or a
 * `SearchToolbar`'s, and over the rows of a sheet's `RowList` its `stickySearchField`.
 */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    searchShortcut: Boolean = false,
) {
    val state = rememberSyncedTextFieldState(query, onQueryChange)
    val focusRequester = remember { FocusRequester() }
    KeyboardShortcutHandler(ScreenShortcuts.Search, enabled = searchShortcut) { focusRequester.requestFocus() }
    SearchFieldBox(
        state = state,
        placeholder = placeholder,
        modifier = if (searchShortcut) {
            modifier
                .focusRequester(focusRequester)
                // Taken before the window's Esc, which goes back
                .onPreviewKeyEvent { event ->
                    if (event.key != Key.Escape || query.isEmpty()) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyDown) onQueryChange("")
                    true
                }
        } else {
            modifier
        },
        onSearch = onSearch,
        shortcut = ScreenShortcuts.Search.takeIf { searchShortcut },
    )
}

/**
 * A search field over a [state] the caller owns, for a query that is only run on demand, such as a search screen's
 * query field in its app bar. The keyboard's search key runs [onSearch].
 */
@Composable
fun SearchField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
) {
    SearchFieldBox(state = state, placeholder = placeholder, modifier = modifier, onSearch = onSearch, shortcut = null)
}

@Composable
private fun SearchFieldBox(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier,
    onSearch: (() -> Unit)?,
    shortcut: KeyboardShortcut?,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shortcutKeys = shortcut?.keys?.firstOrNull()?.takeIf { LocalKeyboardShortcuts.current != null && !focused }
    BasicTextField(
        state = state,
        modifier = modifier.typingFocus().upAndDownLeave(),
        interactionSource = interactionSource,
        textStyle = searchFieldTextStyle(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { onSearch?.invoke() },
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(KatariTheme.colors.onSurface),
        decorator = { innerTextField ->
            SearchFieldFrame(
                query = state.text.toString(),
                placeholder = placeholder,
                clearLabel = stringResource(MR.strings.action_clear),
                onClear = { state.clearText() },
                focused = focused,
                shortcut = shortcutKeys,
                innerTextField = innerTextField,
            )
        },
    )
}
