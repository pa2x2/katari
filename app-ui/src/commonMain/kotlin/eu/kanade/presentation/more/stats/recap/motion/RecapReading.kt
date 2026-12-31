package eu.kanade.presentation.more.stats.recap.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.content.StoryLetters
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import java.text.BreakIterator

/*
 * What there is to read on a page, which the story leaves time for. Labels on a drawing, such as the hours along a day,
 * aren't read one by one and stay plain [Text].
 */

/** A sentence or a small line of a page. */
@Composable
internal fun RecapText(
    text: String,
    role: TextRole,
    modifier: Modifier = Modifier,
    tone: ContentTone = ContentTone.Inherit,
    maxLines: Int = Int.MAX_VALUE,
) {
    RecapReadingTime(text)
    Text(text = text, role = role, modifier = modifier, tone = tone, maxLines = maxLines)
}

/** A name, a statement or a figure of a page in its large lettering; see [StoryLetters]. */
@Composable
internal fun RecapLetters(
    text: String,
    role: StoryLetterRole,
    modifier: Modifier = Modifier,
    tone: ContentTone = ContentTone.Inherit,
    longest: String = text,
    maxLines: Int = Int.MAX_VALUE,
) {
    RecapReadingTime(longest)
    StoryLetters(text = text, role = role, modifier = modifier, tone = tone, longest = longest, maxLines = maxLines)
}

/** Leaves time to read [text], for words a page draws in another way. */
@Composable
internal fun RecapReadingTime(text: String) {
    val clock = LocalRecapClock.current
    DisposableEffect(clock, text) {
        val words = countWords(text)
        clock.expectWords(words)
        onDispose { clock.expectWords(-words) }
    }
}

// By the language's own breaks, as Japanese or Thai put no spaces between words.
private fun countWords(text: String): Int {
    val breaks = BreakIterator.getWordInstance().apply { setText(text) }
    return generateSequence(breaks.first()) { breaks.next() }
        .takeWhile { it != BreakIterator.DONE }
        .zipWithNext()
        .count { (start, end) -> text.substring(start, end).any(Char::isLetterOrDigit) }
}
