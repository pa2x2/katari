package app.katari.presentation.kit.field

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.placeCursorAtEnd
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.TextRange

/**
 * A field's text kept in step with a [text] the caller holds, such as the translator's input or a search: typing is
 * reported through [onTextChange], and a [text] changed from outside, such as a cleared one, replaces what the field
 * shows. A field whose text is only read once it is submitted needs just `rememberTextFieldState`.
 *
 * The caller's [text] trails the typing by a frame or more, so a reported text can come back after newer characters
 * were typed. Such an echo is recognised and skipped; writing it into the field would drop those characters.
 *
 * A caller that may answer typing with a text it held before, as one that shortens what is typed does, counts its own
 * changes in [changes]: by the text alone such a change looks like an echo, or like none.
 */
@Composable
fun rememberSyncedTextFieldState(text: String, onTextChange: (String) -> Unit, changes: Int = 0): TextFieldState {
    val state = rememberTextFieldState(text)
    val currentOnTextChange by rememberUpdatedState(onTextChange)
    val echoes = remember { TextEchoes(text, changes) }
    LaunchedEffect(text, changes) {
        if (!echoes.isEcho(text, changes) && state.text.toString() != text) state.replaceText(text)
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

/** The cursor stays ahead of what follows it, where [text] ends in the same, and goes to the end otherwise. */
private fun TextFieldState.replaceText(text: String) = edit {
    val following = asCharSequence().substring(selection.max)
    replace(0, length, text)
    if (text.endsWith(following)) selection = TextRange(text.length - following.length) else placeCursorAtEnd()
}

/** Texts reported to the caller, oldest first, that have not come back from it yet. */
internal class TextEchoes(initial: String, private var changes: Int = 0) {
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
     * settled too. False means the text was changed from outside, as it always was when [changes] moved.
     */
    fun isEcho(text: String, changes: Int = this.changes): Boolean {
        val index = if (changes == this.changes) pending.indexOf(text) else -1
        this.changes = changes
        if (index < 0) {
            pending.clear()
            latest = text
            return false
        }
        repeat(index + 1) { pending.removeFirst() }
        return true
    }
}
