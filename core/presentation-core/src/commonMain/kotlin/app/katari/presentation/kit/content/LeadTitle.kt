package app.katari.presentation.kit.content

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.katari.presentation.kit.theme.HEAVY_LETTER_SPACING
import app.katari.presentation.kit.theme.inTitleFonts
import app.katari.presentation.kit.theme.titleLineHeight

/**
 * The name of a work heading its own page, such as a series, film or book, in the heaviest letters the app has. A short
 * one is set large and a longer one smaller, so it takes four lines at most and no word breaks. One too long for that
 * is cut after its sixth line at the smallest size: [onCut] says whether it is, so the page can show it whole
 * elsewhere. Names in lists, sheets and app bars, and headings that name no work, are a [Text] in their role.
 */
@Composable
fun LeadTitle(text: String, modifier: Modifier = Modifier, onCut: (Boolean) -> Unit = {}) {
    androidx.compose.material3.Text(
        text = inTitleFonts(text),
        modifier = modifier,
        overflow = TextOverflow.Ellipsis,
        maxLines = MAX_LINES,
        onTextLayout = { onCut(it.hasVisualOverflow) },
        autoSize = LeadTitleSizes,
        style = heavyTitleStyle(text).alignedInLayout(),
    )
}

/** The type a work's name, [text], is set in where it stands for the work. The size is the caller's. */
@Composable
internal fun heavyTitleStyle(text: String): TextStyle = MaterialTheme.typography.headlineLarge.copy(
    fontWeight = FontWeight.Black,
    letterSpacing = HEAVY_LETTER_SPACING,
    lineHeight = heavyLineHeight(text).em,
    // Together they hyphenate only a word wider than the line
    hyphens = Hyphens.Auto,
    lineBreak = LineBreak.Simple,
)

/** The largest size that keeps the title within [LINES_WANTED] with its words whole, or the smallest there is. */
private data object LeadTitleSizes : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        SIZES.firstOrNull { size ->
            val layout = performLayout(constraints, text, size)
            layout.lineCount <= LINES_WANTED && !layout.breaksWord()
        } ?: SIZES.last()

    private val SIZES = listOf(38.sp, 34.sp, 30.sp, 26.sp, 22.sp)
}

private const val LINES_WANTED = 4
private const val MAX_LINES = 6

/** In shares of the letters' size. */
internal fun heavyLineHeight(text: CharSequence): Float = titleLineHeight(text, latin = 1.12f)
