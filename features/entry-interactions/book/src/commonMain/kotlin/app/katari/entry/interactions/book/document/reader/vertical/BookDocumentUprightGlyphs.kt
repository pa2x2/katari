package app.katari.entry.interactions.book.document.reader.vertical

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import app.katari.presentation.kit.content.documentSpanStyle

/**
 * Stands the upright characters of vertical text up. Text in a vertical frame ([quarterTurned]) is laid out as lines,
 * which the frame turns into columns running right to left, so its letters lie along the column as a Latin word
 * should; the characters [uprightRuns] picks are left blank ([hiding]) and drawn here instead, each turned back a
 * quarter turn about the middle of its em box and in the font's vertical forms, so a kanji stands upright and a bracket
 * or a long-vowel mark takes its vertical shape. Digits set across the column take one em along it, squeezed into one
 * em across it when wider, as `text-combine-upright` sets them. Runs are measured once for every text of the reader,
 * since a book repeats its characters.
 */
internal class BookDocumentUprightGlyphs(private val measurer: TextMeasurer) {
    private val measured = object : LinkedHashMap<Pair<String, TextStyle>, TextLayoutResult>(
        MEASURED_RUNS,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<String, TextStyle>, TextLayoutResult>) =
            size > MEASURED_RUNS
    }

    /**
     * [text], laid out in [style], with its upright runs left blank over every style it has, links' too, so only
     * [placed] draws them.
     */
    fun hiding(text: AnnotatedString, style: TextStyle): AnnotatedString {
        val runs = uprightRuns(text.text)
        if (runs.isEmpty()) return text
        return AnnotatedString.Builder(text).apply {
            runs.forEach { run ->
                val blank = if (run.combined) {
                    val glyph = measure(text.text.substring(run.range.first, run.range.last + 1), text, style, run)
                    val fontSize = with(glyph.layoutInput.density) { glyph.layoutInput.style.fontSize.toPx() }
                    // Spread over the run's characters, the spacing that makes it one em long, as long as it stands
                    HIDDEN.copy(letterSpacing = ((1f - glyph.size.width / fontSize) / run.range.count()).em)
                } else {
                    HIDDEN
                }
                addStyle(blank, run.range.first, run.range.last + 1)
            }
        }.toAnnotatedString()
    }

    /** The upright runs of [layout], drawn with its top left at [origin], where [drawUpright] stands them up. */
    fun placed(layout: TextLayoutResult, origin: Offset = Offset.Zero): List<UprightGlyph> {
        val input = layout.layoutInput
        return uprightRuns(input.text.text).mapNotNull { run ->
            val start = run.range.first
            val end = run.range.last + 1
            val characters = input.text.text.substring(start, end)
            if (characters.isBlank()) return@mapNotNull null
            val first = layout.getBoundingBox(start)
            val last = layout.getBoundingBox(end - 1)
            val glyph = measure(characters, input.text, input.style, run, input)
            val fontSize = with(input.density) { glyph.layoutInput.style.fontSize.toPx() }
            val middle = fontSize * EM_BOX_MIDDLE
            val pivot = origin + Offset(
                (minOf(first.left, last.left) + maxOf(first.right, last.right)) / 2f,
                layout.getLineBaseline(layout.getLineForOffset(start)) - middle,
            )
            UprightGlyph(
                pivot = pivot,
                topLeft = Offset(pivot.x - glyph.size.width / 2f, pivot.y - glyph.firstBaseline + middle),
                layout = glyph,
                widthScale = if (run.combined) minOf(1f, fontSize / glyph.size.width) else 1f,
            )
        }
    }

    // The run's characters laid out on their own as they are drawn: in the style the text gives them, without the
    // blank that hides them, in the font's vertical forms
    private fun measure(
        characters: String,
        text: AnnotatedString,
        base: TextStyle,
        run: BookDocumentUprightRun,
        input: TextLayoutInput? = null,
    ): TextLayoutResult {
        val own = text.spanStyles
            .filter { !it.blanksUpright() && run.range.first >= it.start && run.range.first < it.end }
            .fold(documentSpanStyle()) { merged, span -> merged.merge(span.item) }
        val merged = base.merge(own)
        val style = merged.copy(
            color = merged.color.takeIf { it != Color.Unspecified } ?: base.color,
            background = Color.Unspecified,
            textDecoration = TextDecoration.None,
            letterSpacing = TextUnit.Unspecified,
            lineHeight = TextUnit.Unspecified,
            lineHeightStyle = null,
            textIndent = null,
            textAlign = TextAlign.Unspecified,
            baselineShift = null,
            fontFeatureSettings = listOfNotNull(merged.fontFeatureSettings, VERTICAL_FORMS).joinToString(", "),
        )
        return measured.getOrPut(characters to style) {
            if (input == null) {
                measurer.measure(AnnotatedString(characters), style, softWrap = false)
            } else {
                measurer.measure(
                    text = AnnotatedString(characters),
                    style = style,
                    softWrap = false,
                    density = input.density,
                    layoutDirection = input.layoutDirection,
                    fontFamilyResolver = input.fontFamilyResolver,
                )
            }
        }
    }
}

/** Whether this span is the blank [BookDocumentUprightGlyphs.hiding] leaves an upright run, not a style of the text. */
internal fun AnnotatedString.Range<SpanStyle>.blanksUpright(): Boolean = item.shadow === BLANK_SHADOW

/**
 * One upright run: [layout] drawn at [topLeft], turned back a quarter turn about [pivot], the middle of its em box, and
 * narrowed by [widthScale] across the column.
 */
internal class UprightGlyph(val pivot: Offset, val topLeft: Offset, val layout: TextLayoutResult, val widthScale: Float)

internal fun DrawScope.drawUpright(glyphs: List<UprightGlyph>) {
    glyphs.forEach { glyph ->
        rotate(-QUARTER_TURN, glyph.pivot) {
            scale(scaleX = glyph.widthScale, scaleY = 1f, pivot = glyph.pivot) {
                drawText(glyph.layout, topLeft = glyph.topLeft)
            }
        }
    }
}

/** Draws the upright runs of the text [layout] gives over it; see [BookDocumentUprightGlyphs]. */
internal fun Modifier.uprightGlyphs(glyphs: BookDocumentUprightGlyphs, layout: () -> TextLayoutResult?): Modifier =
    drawWithCache {
        val placed = layout()?.let(glyphs::placed).orEmpty()
        if (placed.isEmpty()) return@drawWithCache onDrawWithContent { drawContent() }
        // Recorded once per layout, so scrolling and selecting redraw a layer rather than every character
        val recorded = obtainGraphicsLayer().apply { record { drawUpright(placed) } }
        onDrawWithContent {
            drawContent()
            drawLayer(recorded)
        }
    }

@Composable
internal fun rememberBookDocumentUprightGlyphs(): BookDocumentUprightGlyphs {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    return remember(measurer) { BookDocumentUprightGlyphs(measurer) }
}

/** How the text here stands its upright characters up, null where it is set in horizontal lines. */
internal val LocalBookDocumentUprightGlyphs = staticCompositionLocalOf<BookDocumentUprightGlyphs?> { null }

/**
 * The em box of a CJK font reaches about 0.88 em above the baseline and 0.12 em below it, so its middle, about which
 * an upright character turns, lies 0.38 em above the baseline.
 */
internal const val EM_BOX_TOP = 0.88f
internal const val EM_BOX_BOTTOM = 0.12f
private const val EM_BOX_MIDDLE = (EM_BOX_TOP - EM_BOX_BOTTOM) / 2f

internal const val QUARTER_TURN = 90f

// Blank, with a blank shadow over any the text has: Shadow.None is black, and Compose draws a shadow without blur. The
// shadow marks every blank, whatever spacing it gives its run.
private val BLANK_SHADOW = Shadow(color = Color.Transparent)
private val HIDDEN = documentSpanStyle(color = Color.Transparent, shadow = BLANK_SHADOW)

private const val VERTICAL_FORMS = "vert"
private const val MEASURED_RUNS = 4_096
