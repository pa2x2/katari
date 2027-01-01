package app.katari.presentation.kit.content

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.StoryScriptFonts
import app.katari.presentation.kit.theme.color
import app.katari.presentation.kit.theme.storyFontFamily
import app.katari.presentation.kit.theme.storyScriptFonts
import app.katari.presentation.kit.theme.titleLineHeight
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** What a piece of a story page's large lettering is for. The role fixes its size and how it fits its room. */
enum class StoryLetterRole {
    /** A numeral that fills the page behind everything else. */
    Backdrop,

    /** The page's one figure, on a single line that gets smaller when the figure is long or its room is low. */
    Hero,

    /** A figure that shares the page with others, on a single line that gets smaller as [Hero]'s does. */
    Figure,

    /** A name or a statement the page is about. It is never cut: long ones step down in size, line by line. */
    Title,

    /** The line that opens a page, and short figures beside others. Steps down a little to keep its words whole. */
    Heading,

    /** Names and headings among smaller things, which step down as [Heading] does. */
    Small,

    /**
     * A name in a box of a given height, such as on the spine of a book: as large as the box allows, and cut only when
     * it doesn't fit at the smallest size.
     */
    Boxed,
}

/**
 * The large lettering of a shared story page, such as a statistics recap's figures, names and headings, in narrow heavy
 * letters that look the same on every device. Its line heights are exact, so a page laid out at a fixed size comes out
 * alike everywhere. The page's sentences are [Text] in the story's own type scale.
 *
 * @param longest the longest text this will show, for a figure that counts up: it keeps the size that one fits at.
 * @param maxLines cuts a [StoryLetterRole.Heading] or [StoryLetterRole.Small] name after as many lines, once it doesn't
 *   fit them at its smallest size.
 */
@Composable
fun StoryLetters(
    text: String,
    role: StoryLetterRole,
    modifier: Modifier = Modifier,
    tone: ContentTone = ContentTone.Inherit,
    textAlign: TextAlign = TextAlign.Start,
    longest: String = text,
    maxLines: Int = Int.MAX_VALUE,
) {
    val measurer = rememberTextMeasurer()
    val scripts = storyScriptFonts()
    val face = role.face()
    val family = storyFontFamily(face.weight, face.width, face.opticalSize)
    val style = remember(face, family) { face.style(family) }.inDirectionOf(text)
    val color = tone.color(fallback = LocalContentColor.current)
    val fitting = remember(measurer, scripts, style, role, text) {
        StoryLettering(measurer, scripts, style, role, titleLineHeight(text, role.face().lineHeight))
    }
    var lines by remember { mutableStateOf(emptyList<PlacedLine>()) }
    Spacer(
        modifier
            .semantics { this.text = AnnotatedString(text) }
            .layout { measurable, constraints ->
                val lettered = fitting.fit(text, longest, maxLines, constraints, this)
                val width = (if (constraints.hasFixedWidth) constraints.maxWidth else lettered.width)
                    .coerceIn(constraints.minWidth, constraints.maxWidth)
                val height = lettered.height.coerceIn(constraints.minHeight, constraints.maxHeight)
                val boxTop = if (role == StoryLetterRole.Boxed) (height - lettered.height) / 2f else 0f
                lines = lettered.lines.mapIndexed { index, line ->
                    // A line box shorter than the font's own keeps the letters in its middle.
                    val y = boxTop + index * lettered.lineHeight + (lettered.lineHeight - line.size.height) / 2f
                    PlacedLine(line, Offset(textAlign.offset(line.size.width, width, layoutDirection), y))
                }
                val placeable = measurable.measure(Constraints.fixed(width, height))
                val baselines = lines.firstOrNull()?.let {
                    mapOf<AlignmentLine, Int>(FirstBaseline to (it.topLeft.y + it.layout.firstBaseline).roundToInt())
                }
                layout(width, height, baselines.orEmpty()) { placeable.place(0, 0) }
            }
            .drawBehind { lines.forEach { drawText(it.layout, color, it.topLeft) } },
    )
}

private class PlacedLine(val layout: TextLayoutResult, val topLeft: Offset)

/** @param lineHeight of one line, in multiples of the size. */
private class StoryFace(
    val size: Float,
    val lineHeight: Float,
    val weight: Int,
    val width: Float,
    val opticalSize: Float = size.coerceAtMost(MAX_OPTICAL_SIZE),
) {
    fun style(family: FontFamily) = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(weight),
        fontSize = size.sp,
        // Digits as wide as each other, so a figure counting up doesn't shake.
        fontFeatureSettings = "tnum",
    )
}

private fun StoryLetterRole.face(): StoryFace = when (this) {
    StoryLetterRole.Backdrop -> StoryFace(480f, 0.84f, weight = 900, width = 100f)
    StoryLetterRole.Hero -> StoryFace(150f, 0.82f, weight = 900, width = 30f)
    StoryLetterRole.Figure -> StoryFace(88f, 0.93f, weight = 900, width = 30f)
    StoryLetterRole.Title -> StoryFace(36f, 1.08f, weight = 850, width = 40f)
    StoryLetterRole.Heading -> StoryFace(24f, 1.17f, weight = 750, width = 60f)
    StoryLetterRole.Small -> StoryFace(16f, 1.25f, weight = 650, width = 100f, opticalSize = 18f)
    StoryLetterRole.Boxed -> StoryFace(BOX_SIZES.first(), 1.1f, weight = 800, width = 75f, opticalSize = 18f)
}

private class Lettered(val lines: List<TextLayoutResult>, val lineHeight: Float) {
    val width: Int = lines.maxOfOrNull { it.size.width } ?: 0
    val height: Int = ceil(lines.size * lineHeight).toInt()
}

/** Fits a text into its room by the rule of its [role], one laid out line at a time. */
private class StoryLettering(
    private val measurer: TextMeasurer,
    private val scripts: StoryScriptFonts,
    private val style: TextStyle,
    private val role: StoryLetterRole,
    private val lineHeight: Float,
) {
    fun fit(
        text: String,
        longest: String,
        maxLines: Int,
        constraints: Constraints,
        density: Density,
    ): Lettered = with(density) {
        when (role) {
            StoryLetterRole.Backdrop, StoryLetterRole.Hero, StoryLetterRole.Figure -> {
                val natural = line(longest, style.fontSize).size.width.toFloat()
                val byWidth = if (constraints.hasBoundedWidth) constraints.maxWidth / natural else 1f
                val byHeight = if (constraints.hasBoundedHeight) {
                    constraints.maxHeight / (style.fontSize.toPx() * lineHeight)
                } else {
                    1f
                }
                val size = style.fontSize * minOf(1f, byWidth, byHeight)
                Lettered(listOf(line(text, size)), size.toPx() * lineHeight)
            }
            StoryLetterRole.Title -> {
                val (size, _) = TITLE_STEPS.first { (size, most) ->
                    val laid = wrapped(text, size.sp, constraints.maxWidth)
                    (laid.lineCount <= most && laid.fitsWords(constraints.maxWidth)) || size == TITLE_STEPS.last().first
                }
                lines(text, size.sp, constraints.maxWidth)
            }
            StoryLetterRole.Heading, StoryLetterRole.Small -> {
                val sizes = NAME_STEPS.map { style.fontSize * it }
                val size = sizes.firstOrNull { size ->
                    val laid = wrapped(text, size, constraints.maxWidth)
                    laid.lineCount <= maxLines && laid.fitsWords(constraints.maxWidth)
                }
                lines(text, size ?: sizes.last(), constraints.maxWidth, maxLines)
            }
            StoryLetterRole.Boxed -> boxed(text, constraints)
        }
    }

    private fun Density.boxed(text: String, constraints: Constraints): Lettered {
        val room = constraints.maxHeight.toFloat()
        val largest = maxOf(room.toDp().value * BOX_LARGEST_SHARE, BOX_SIZES.last())
        BOX_SIZES.filter { it <= largest }.forEach { size ->
            val laid = wrapped(text, size.sp, constraints.maxWidth)
            val fits = laid.lineCount * size.sp.toPx() * lineHeight <= room && laid.fitsWords(constraints.maxWidth)
            if (fits) return lines(text, size.sp, constraints.maxWidth)
        }
        val size = BOX_SIZES.last().sp
        return lines(text, size, constraints.maxWidth, most = floor(room / (size.toPx() * lineHeight)).toInt())
    }

    /** [text] broken into lines of about the same length, as many as it takes at [size]; past [most] it is cut. */
    private fun Density.lines(text: String, size: TextUnit, maxWidth: Int, most: Int = Int.MAX_VALUE): Lettered {
        val greedy = wrapped(text, size, maxWidth)
        val laid = if (greedy.lineCount in 2..most) balanced(text, size, maxWidth, greedy) else greedy
        val shown = laid.lineCount.coerceAtMost(most.coerceAtLeast(1))
        val lines = List(shown) { index ->
            val start = laid.getLineStart(index)
            val cut = index == shown - 1 && shown < laid.lineCount
            line(text.substring(start, if (cut) text.length else laid.getLineEnd(index)).trim(), size, maxWidth)
        }
        return Lettered(lines, size.toPx() * lineHeight)
    }

    private fun balanced(text: String, size: TextUnit, maxWidth: Int, greedy: TextLayoutResult): TextLayoutResult {
        var narrow = greedy.multiParagraph.minIntrinsicWidth.roundToInt().coerceAtMost(maxWidth)
        var wide = maxWidth
        var best = greedy
        repeat(BALANCE_STEPS) {
            val middle = (narrow + wide) / 2
            val laid = wrapped(text, size, middle)
            if (laid.lineCount <= greedy.lineCount) {
                best = laid
                wide = middle
            } else {
                narrow = middle
            }
        }
        return best
    }

    private fun wrapped(text: String, size: TextUnit, maxWidth: Int): TextLayoutResult = measurer.measure(
        scripts.set(text),
        style.copy(fontSize = size),
        constraints = Constraints(maxWidth = maxWidth),
    )

    private fun line(text: String, size: TextUnit, maxWidth: Int = Constraints.Infinity): TextLayoutResult =
        measurer.measure(
            scripts.set(text),
            style.copy(fontSize = size),
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
            maxLines = 1,
            constraints = Constraints(maxWidth = maxWidth),
        )

    // A word wider than its line would be broken in two.
    private fun TextLayoutResult.fitsWords(maxWidth: Int): Boolean =
        multiParagraph.minIntrinsicWidth <= maxWidth
}

private fun TextAlign.offset(line: Int, width: Int, direction: LayoutDirection): Float {
    val spare = (width - line).toFloat()
    return when (this) {
        TextAlign.Center -> spare / 2f
        TextAlign.End -> if (direction == LayoutDirection.Ltr) spare else 0f
        else -> if (direction == LayoutDirection.Ltr) 0f else spare
    }
}

private const val MAX_OPTICAL_SIZE = 144f

/** The sizes a title steps down through, and the most lines it takes before the next. */
private val TITLE_STEPS = listOf(36f to 3, 30f to 4, 24f to 4, 20f to 5, 16f to Int.MAX_VALUE)

/** The sizes a heading or a small name steps down through, against its role's. */
private val NAME_STEPS = listOf(1f, 0.9f, 0.82f)
private val BOX_SIZES = listOf(32f, 28f, 24f, 21f, 18f, 16f, 14.5f, 13f)

/** The largest letters a box takes, as a share of its height, so a single short word doesn't fill a book edge to edge. */
private const val BOX_LARGEST_SHARE = 0.46f
private const val BALANCE_STEPS = 6
