package app.katari.presentation.kit.content

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import app.katari.presentation.kit.pointer.LocalWindowHasMouse

/**
 * Lets the text in [content], such as an error's details, be selected with the mouse and copied with Ctrl+C in a window
 * worked with a mouse. Touch windows leave it as plain text, so a long press there keeps doing what it did. Tab passes
 * it, as the keyboard alone selects nothing in it. [content] is one text, since the container stacks what it holds.
 */
@Composable
internal fun MouseSelectableText(content: @Composable () -> Unit) {
    if (!LocalWindowHasMouse.current) {
        content()
        return
    }
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    SelectionContainer(
        modifier = Modifier
            .hoverable(interactions)
            .onFocusChanged { focused = it.isFocused }
            .focusProperties { canFocus = hovered || focused },
        content = content,
    )
}
