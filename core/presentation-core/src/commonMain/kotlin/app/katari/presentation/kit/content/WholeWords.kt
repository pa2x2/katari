package app.katari.presentation.kit.content

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em

/**
 * Text that wraps between words only: where one word is wider than the room, as at large text sizes, the text is drawn
 * in smaller steps until the word fits. One too long even for the smallest step is broken at that size.
 */
internal data object WholeWords : TextAutoSize {
    // In em, so the last size tried is the size returned and its layout is kept rather than done again
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        STEPS.firstOrNull { !performLayout(constraints, text, it).breaksWord() } ?: STEPS.last()

    private val STEPS = listOf(1.em, 0.92.em, 0.84.em, 0.76.em, 0.7.em)
}

/** Whether a line ends inside a word, or between a word and the sign that closes it, such as a comma. */
internal fun TextLayoutResult.breaksWord(): Boolean {
    val text = layoutInput.text
    // Where the text was cut, the line its widest word would have broken on may be among those not laid out
    val cutsWord = multiParagraph.didExceedMaxLines &&
        multiParagraph.intrinsics.minIntrinsicWidth > layoutInput.constraints.maxWidth
    return cutsWord || (1..<lineCount).any { line ->
        val start = getLineStart(line)
        start in 1..<text.length &&
            text[start - 1].continuesWord() &&
            (text[start].continuesWord() || text[start] in CLOSING_SIGNS)
    }
}

/** Whether a line can't break beside this character. Thai and the scripts after it, up to kanji, write no spaces. */
private fun Char.continuesWord() = (isLetterOrDigit() && this < FIRST_SPACELESS_SCRIPT) || this in APOSTROPHES

private const val CLOSING_SIGNS = ",.;:!?\u2026)]\u201D"
private const val APOSTROPHES = "'\u2019"
private const val FIRST_SPACELESS_SCRIPT = '\u0E00'
