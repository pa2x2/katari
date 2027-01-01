package app.katari.presentation.kit.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.color
import tachiyomi.i18n.text.setApart

/**
 * A run of text in one tone, for [TonedText].
 *
 * @param keepWhole moves the span to the next line as a whole instead of breaking it between its words, for a short
 * label such as "16 failed" that reads wrong split in two.
 */
@Immutable
data class TonedSpan(
    val text: String,
    val tone: ContentTone = ContentTone.Inherit,
    val keepWhole: Boolean = false,
)

/**
 * One text made of [spans] that each keep their own tone, such as a filter summary with included values in the accent
 * colour and excluded ones in the error colour. [separator] joins the spans in the text's own colour, in the order
 * the app's language is read in. It wraps and shortens as a whole, unlike texts laid side by side.
 */
@Composable
fun TonedText(
    spans: List<TonedSpan>,
    modifier: Modifier = Modifier,
    role: TextRole? = null,
    separator: String = " · ",
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val text = tonedString(spans, separator, colors = spans.map { it.tone.color() })
    Text(text = text, modifier = modifier, role = role, maxLines = maxLines, minLines = minLines, overflow = overflow)
}

/** The text [TonedText] shows of [spans], in their [colors] when given. */
internal fun tonedString(
    spans: List<TonedSpan>,
    separator: String,
    colors: List<Color> = emptyList(),
): AnnotatedString =
    buildAnnotatedString {
        spans.forEachIndexed { index, span ->
            if (index > 0) append(separator)
            val color = colors.getOrElse(index) { Color.Unspecified }
            val spanText = (if (span.keepWhole) span.text.replace(' ', NO_BREAK_SPACE) else span.text)
                .let { if (spans.size > 1) it.setApart() else it }
            if (color.isSpecified) {
                withStyle(SpanStyle(color = color)) { append(spanText) }
            } else {
                append(spanText)
            }
        }
    }

private const val NO_BREAK_SPACE = '\u00A0'
