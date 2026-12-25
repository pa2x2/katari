package app.katari.presentation.kit.field

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/**
 * A field's text kept in step with a [text] the caller holds, such as the translator's input or a search: typing is
 * reported through [onTextChange], and a [text] changed from outside, such as a cleared one, replaces what the field
 * shows. A field whose text is only read once it is submitted needs just `rememberTextFieldState`.
 *
 * The caller's [text] trails the typing by a frame or more, so a reported text can come back after newer characters
 * were typed. Such an echo is recognised and skipped; writing it into the field would drop those characters.
 */
@Composable
fun rememberSyncedTextFieldState(text: String, onTextChange: (String) -> Unit): TextFieldState {
    val state = rememberTextFieldState(text)
    val currentOnTextChange by rememberUpdatedState(onTextChange)
    val echoes = remember { TextEchoes(text) }
    LaunchedEffect(text) {
        if (!echoes.isEcho(text) && state.text.toString() != text) state.setTextAndPlaceCursorAtEnd(text)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect {
            if (it != echoes.latest) {
                echoes.reported(it)
                currentOnTextChange(it)
            }
        }
    }
    return state
}

/** Texts reported to the caller, oldest first, that have not come back from it yet. */
internal class TextEchoes(initial: String) {
    private val pending = ArrayDeque<String>()

    /** What the caller holds once every reported text reached it. */
    var latest = initial
        private set

    fun reported(text: String) {
        pending.addLast(text)
        latest = text
    }

    /**
     * Whether [text] is a reported one coming back. The caller may skip some, so the ones reported before it are
     * settled too. False means the text was changed from outside.
     */
    fun isEcho(text: String): Boolean {
        val index = pending.indexOf(text)
        if (index < 0) {
            pending.clear()
            latest = text
            return false
        }
        repeat(index + 1) { pending.removeFirst() }
        return true
    }
}
