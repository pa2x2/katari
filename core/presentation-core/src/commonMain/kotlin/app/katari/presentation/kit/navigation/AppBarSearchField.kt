package app.katari.presentation.kit.navigation

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import app.katari.presentation.kit.field.SearchFieldFrame
import app.katari.presentation.kit.field.clearFocusOnSoftKeyboardHide
import app.katari.presentation.kit.field.rememberSyncedTextFieldState
import app.katari.presentation.kit.field.searchFieldTextStyle
import app.katari.presentation.kit.field.showSoftKeyboard
import app.katari.presentation.kit.focus.LocalFocusRoot
import app.katari.presentation.kit.focus.upAndDownLeave
import app.katari.presentation.kit.layout.RowListMaxWidth
import app.katari.presentation.kit.shortcut.KeyboardShortcut
import app.katari.presentation.kit.shortcut.LocalKeyboardShortcuts
import app.katari.presentation.kit.shortcut.typingFocus
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The search field in a [SearchToolbar] or [SearchAppBar]. Enter, or the keyboard's search key, runs [onSearch] with a
 * query that isn't blank and puts the keyboard away; with [onStepMatch] given, Enter steps to the next match instead
 * and Shift+Enter to the previous one, and the field keeps the cursor for the query to be changed. [focusesAtOnce]
 * focuses the field and opens the keyboard as it first shows, for a field opened to be typed in. [shortcut] shows its
 * keys in the field while it is empty and not focused, in a window with keyboard shortcuts.
 */
@Composable
internal fun AppBarSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    placeholder: String,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    focusesAtOnce: Boolean = false,
    shortcut: KeyboardShortcut? = null,
    matchCounter: String? = null,
    onStepMatch: ((forward: Boolean) -> Unit)? = null,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRoot = LocalFocusRoot.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    fun searchAndClearFocus(byPhysicalKey: Boolean) {
        if (query.isBlank()) return
        onSearch(query)
        keyboardController?.hide()
        if (byPhysicalKey) {
            // While the results are still on their way the field keeps focus, and Down goes to them. Cleared, Android
            // would hand it to the back button, which the Enter's key-up would press.
            val _ = focusRoot?.focusFound()
        } else {
            focusManager.clearFocus()
        }
    }

    val state = rememberSyncedTextFieldState(query, onQueryChange)
    val shortcutKeys = shortcut?.keys?.firstOrNull()?.takeIf { LocalKeyboardShortcuts.current != null && !focused }

    BasicTextField(
        state = state,
        modifier = modifier
            // No wider than the rows under a bar on a list screen, so the field reaches its actions there
            .widthIn(max = RowListMaxWidth)
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .typingFocus()
            .upAndDownLeave()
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
            .showSoftKeyboard(remember { focusesAtOnce })
            .clearFocusOnSoftKeyboardHide(),
        textStyle = searchFieldTextStyle(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { searchAndClearFocus(byPhysicalKey = false) },
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(KatariTheme.colors.onSurface),
        decorator = { innerTextField ->
            SearchFieldFrame(
                query = query,
                placeholder = placeholder,
                clearLabel = stringResource(MR.strings.action_reset),
                onClear = {
                    onQueryChange("")
                    focusRequester.requestFocus()
                },
                focused = focused,
                modifier = Modifier.padding(end = KatariTheme.spacing.s),
                counter = matchCounter,
                shortcut = shortcutKeys,
                innerTextField = innerTextField,
            )
        },
    )
}

// The field keeps this much of the bar; the actions beside it fold into ⋮ to leave it. The field's icon, padding and
// clear button take most of it, so on the narrowest phones the query shows a few characters at a time.
internal val SearchFieldMinWidth = 160.dp

private fun Modifier.runOnEnterKeyPressed(action: () -> Unit): Modifier = this.onPreviewKeyEvent {
    when (it.key) {
        Key.Enter, Key.NumPadEnter -> {
            // Physical keyboards generate two event types:
            // - KeyDown when the key is pressed
            // - KeyUp when the key is released
            if (it.type == KeyEventType.KeyDown) {
                action()
                true
            } else {
                false
            }
        }

        else -> false
    }
}
