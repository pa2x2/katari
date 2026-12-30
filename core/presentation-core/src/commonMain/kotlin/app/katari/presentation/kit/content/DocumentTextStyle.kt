package app.katari.presentation.kit.content

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.TextUnit

/*
 * Text styles for content renderers, such as the book reader, whose text looks the way a document's stylesheet and the
 * reader's text-size setting say: values that come from data, not design. App UI never builds a text style; it picks a
 * TextRole.
 */

/**
 * A paragraph of document text. Every value comes from the document or the reader's settings. [weight] is a CSS font
 * weight, 400 regular and 700 bold; a face without it is drawn bolder than its own. [hyphenate] breaks words
 * at line ends in the paragraph's language, which justified text needs to avoid wide gaps between words.
 * [roomAboveLines] puts all of each line's extra height above its text, the first line's too, for marks drawn over the
 * text such as the readings of Japanese words.
 */
fun documentTextStyle(
    fontSize: TextUnit,
    lineHeight: TextUnit,
    firstLineIndent: TextUnit,
    weight: Int,
    fontFamily: FontFamily,
    textAlign: TextAlign,
    textDirection: TextDirection,
    localeList: LocaleList?,
    color: Color = Color.Unspecified,
    italic: Boolean = false,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    smallCaps: Boolean = false,
    shadow: Shadow? = null,
    hyphenate: Boolean = false,
    roomAboveLines: Boolean = false,
): TextStyle = TextStyle(
    color = color,
    fontSize = fontSize,
    fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    letterSpacing = letterSpacing,
    fontFeatureSettings = if (smallCaps) SMALL_CAPS else null,
    shadow = shadow,
    lineHeight = lineHeight,
    textIndent = TextIndent(firstLine = firstLineIndent),
    textDirection = textDirection,
    localeList = localeList,
    fontWeight = FontWeight(weight),
    fontFamily = fontFamily,
    textAlign = textAlign,
    hyphens = if (hyphenate) Hyphens.Auto else Hyphens.None,
    lineBreak = if (hyphenate) LineBreak.Paragraph else LineBreak.Unspecified,
    lineHeightStyle = if (roomAboveLines) ROOM_ABOVE_LINES else ROOM_AROUND_LINES,
)

// Every line keeps its extra height, half above and half below, as in CSS. Compose would drop it at a paragraph's first
// and last lines, which draws paragraphs closer together than their margins say.
private val ROOM_AROUND_LINES = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private val ROOM_ABOVE_LINES = LineHeightStyle(LineHeightStyle.Alignment.Bottom, LineHeightStyle.Trim.None)

/**
 * A run inside document text that the document styles on its own, such as emphasis or a link. Values left at their
 * defaults keep the surrounding text's style. [weight] is a CSS font weight, as [documentTextStyle] takes.
 */
fun documentSpanStyle(
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    weight: Int? = null,
    italic: Boolean? = null,
    fontFamily: FontFamily? = null,
    textDecoration: TextDecoration? = null,
    baselineShift: BaselineShift? = null,
    localeList: LocaleList? = null,
    background: Color = Color.Unspecified,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    smallCaps: Boolean = false,
    shadow: Shadow? = null,
): SpanStyle = SpanStyle(
    color = color,
    background = background,
    letterSpacing = letterSpacing,
    fontFeatureSettings = if (smallCaps) SMALL_CAPS else null,
    shadow = shadow,
    fontSize = fontSize,
    fontWeight = weight?.let(::FontWeight),
    fontStyle = italic?.let { if (it) FontStyle.Italic else FontStyle.Normal },
    fontFamily = fontFamily,
    textDecoration = textDecoration,
    baselineShift = baselineShift,
    localeList = localeList,
)

// OpenType small capitals; fonts without the feature draw ordinary lowercase.
private const val SMALL_CAPS = "smcp"
