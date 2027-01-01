package app.katari.presentation.kit.content

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalTitleFamilies
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.color
import app.katari.presentation.kit.theme.defaultColor
import app.katari.presentation.kit.theme.hasArabic
import app.katari.presentation.kit.theme.inTitleFonts
import app.katari.presentation.kit.theme.style
import tachiyomi.i18n.text.runsRightToLeft

/**
 * Text in one of the kit's roles. A null [role] takes the style of the enclosing kit component, such as a button's
 * label style, so text inside components never sets its own.
 *
 * @param shrinkTo keeps the text on one line, shrinking it from [role]'s size down to this role's when it does not
 * fit, such as a large figure that must stay whole. Needs a [role].
 * @param wholeWords wraps between words only, drawing the text smaller where a word is wider than the room, such as a
 * button's label at the largest text sizes.
 */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    role: TextRole? = null,
    tone: ContentTone = ContentTone.Inherit,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    shrinkTo: TextRole? = null,
    wholeWords: Boolean = false,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    val shrinksOnOneLine = role != null && shrinkTo != null
    val autoSize = when {
        shrinksOnOneLine -> {
            val typography = MaterialTheme.typography
            TextAutoSize.StepBased(
                minFontSize = shrinkTo.style(typography).fontSize,
                maxFontSize = role.style(typography).fontSize,
            )
        }
        wholeWords -> WholeWords
        else -> null
    }
    val style = resolveStyle(role).alignedInLayout(textAlign).inDirectionOf(text)
    val color = tone.color(fallback = role?.defaultColor() ?: Color.Unspecified)
    val lines = if (shrinksOnOneLine) 1 else maxLines
    if (style.fontFamily == LocalTitleFamilies.current?.title && text.hasArabic()) {
        androidx.compose.material3.Text(
            text = inTitleFonts(text),
            modifier = modifier,
            color = color,
            overflow = overflow,
            softWrap = softWrap,
            maxLines = lines,
            minLines = minLines,
            onTextLayout = onTextLayout ?: {},
            autoSize = autoSize,
            style = style,
        )
    } else {
        androidx.compose.material3.Text(
            text = text,
            modifier = modifier,
            color = color,
            overflow = overflow,
            softWrap = softWrap,
            maxLines = lines,
            minLines = minLines,
            onTextLayout = onTextLayout,
            autoSize = autoSize,
            style = style,
        )
    }
}

@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    role: TextRole? = null,
    tone: ContentTone = ContentTone.Inherit,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = emptyMap(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    val style = resolveStyle(role).alignedInLayout(textAlign).inDirectionOf(text)
    androidx.compose.material3.Text(
        text = if (style.fontFamily == LocalTitleFamilies.current?.title) inTitleFonts(text) else text,
        modifier = modifier,
        color = tone.color(fallback = role?.defaultColor() ?: Color.Unspecified),
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        inlineContent = inlineContent,
        onTextLayout = onTextLayout,
        style = style,
    )
}

/**
 * The role's style for text measured and drawn on a Canvas, such as labels in a chart; composed text uses [Text]. It
 * carries no colour: pass one from KatariTheme.colors when drawing.
 */
val TextRole.drawingStyle: TextStyle
    @Composable
    @ReadOnlyComposable
    get() = style(MaterialTheme.typography)

/** How tall one line of text in this role is, for areas sized by how many lines they show. */
val TextRole.lineHeight: Dp
    @Composable
    @ReadOnlyComposable
    get() = with(LocalDensity.current) { style(MaterialTheme.typography).lineHeight.toDp() }

/** Makes text without its own role inside [content] use [role]'s style, for a surface whose text is mostly of one kind. */
@Composable
fun ProvideTextRole(role: TextRole, content: @Composable () -> Unit) {
    ProvideTextStyle(role.style(MaterialTheme.typography), content)
}

/**
 * This style with its lines at the sides the layout gives them, [textAlign] or the style's own. `Start` and `End` by
 * themselves follow the text's direction, which would put an English name in an Arabic list at the list's other edge.
 */
@Composable
@ReadOnlyComposable
internal fun TextStyle.alignedInLayout(textAlign: TextAlign? = null): TextStyle {
    val isRightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    return copy(
        textAlign = when (val align = textAlign ?: this.textAlign) {
            TextAlign.Start, TextAlign.Unspecified -> if (isRightToLeft) TextAlign.Right else TextAlign.Left
            TextAlign.End -> if (isRightToLeft) TextAlign.Left else TextAlign.Right
            else -> align
        },
    )
}

@Composable
@ReadOnlyComposable
internal fun TextStyle.inDirectionOf(text: CharSequence): TextStyle {
    val rightToLeft = text.runsRightToLeft(inRightToLeftLayout = LocalLayoutDirection.current == LayoutDirection.Rtl)
    return copy(textDirection = if (rightToLeft) TextDirection.Rtl else TextDirection.Ltr)
}

@Composable
private fun resolveStyle(role: TextRole?): TextStyle {
    val style = role?.style(MaterialTheme.typography) ?: LocalTextStyle.current
    return if (LocalTabularFigures.current) style.copy(fontFeatureSettings = TABULAR_FIGURES) else style
}

/**
 * Digits as wide as each other in the texts under it, such as a row's percent while work goes on, so the text keeps
 * its size as the figures change: a text that changes size is announced to accessibility services as a change.
 */
internal val LocalTabularFigures = staticCompositionLocalOf { false }

private const val TABULAR_FIGURES = "tnum"
