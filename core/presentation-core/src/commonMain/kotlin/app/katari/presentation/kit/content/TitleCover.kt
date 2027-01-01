package app.katari.presentation.kit.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.surface.DotSpacing
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TEXT_CONTRAST
import app.katari.presentation.kit.theme.contrastWith
import app.katari.presentation.kit.theme.inTitleFonts
import app.katari.presentation.kit.theme.readableOn
import kotlin.math.roundToInt

/** What a [rememberTitleCover] has written on it. */
sealed interface CoverLettering {
    /** Its title's first letter, for a cover with the title printed under or beside it. */
    data object Initial : CoverLettering

    /**
     * Its whole title, kept clear of what the caller puts on the cover: badges down to [head] pixels, known only once
     * they are laid out, and something such as a button in the lowest [foot].
     */
    data class Title(val foot: Dp = 0.dp, val head: IntState? = null) : CoverLettering
}

/**
 * A cover for something that has none or whose picture doesn't load, such as a library entry of a source without
 * pictures: its [title] in heavy type on the theme's colours. The title decides how the cover's lighter part is cut,
 * so covers side by side differ and each stays the same everywhere. A long title is set smaller, then cut, and a cover
 * too small to read shows the first letter whatever the [lettering]. It says nothing to screen readers. For a missing
 * icon, use a [app.katari.presentation.kit.surface.LetterTile].
 */
@Composable
fun rememberTitleCover(title: String, lettering: CoverLettering): Painter {
    val colors = KatariTheme.colors
    val style = heavyTitleStyle(title)
    val density = LocalDensity.current
    val fonts = LocalFontFamilyResolver.current
    val languages = LocalLocaleList.current
    val words = inTitleFonts(remember(title) { title.trim() })
    val initial = inTitleFonts(remember(title) { firstLetter(title) })
    return remember(words, initial, lettering, colors, style, density, fonts, languages) {
        val fill = colors.secondaryContainer
        val letters = colors.onSecondaryContainer.readableOn(fill)
        TitleCoverPainter(
            title = words,
            initial = initial,
            lettering = lettering,
            fill = fill,
            cut = fill.cutUnder(letters),
            dots = colors.primary.copy(alpha = DOT_ALPHA),
            letters = letters,
            style = style.copy(textDirection = TextDirection.Content),
            density = density,
            fonts = fonts,
            languages = languages,
        )
    }
}

/** This fill a step toward the [letters], or away from them where they would no longer read on it. */
private fun Color.cutUnder(letters: Color): Color {
    val toward = lerp(this, letters, CUT_STRENGTH)
    if (letters.contrastWith(toward) >= TEXT_CONTRAST) return toward
    return lerp(this, if (letters.luminance() > luminance()) Color.Black else Color.White, CUT_STRENGTH)
}

private class TitleCoverPainter(
    private val title: AnnotatedString,
    private val initial: AnnotatedString,
    private val lettering: CoverLettering,
    private val fill: Color,
    private val cut: Color,
    private val dots: Color,
    private val letters: Color,
    private val style: TextStyle,
    private val density: Density,
    private val fonts: FontFamily.Resolver,
    private val languages: LocaleList,
) : Painter() {
    private var direction = LayoutDirection.Ltr
    private var drawing: Drawing? = null

    override val intrinsicSize: Size get() = Size.Unspecified

    override fun applyLayoutDirection(layoutDirection: LayoutDirection): Boolean {
        if (direction != layoutDirection) drawing = null
        direction = layoutDirection
        return true
    }

    override fun DrawScope.onDraw() {
        if (size.minDimension < 1f) return
        val head = (lettering as? CoverLettering.Title)?.head?.intValue ?: 0
        val drawing = drawing?.takeIf { it.size == size && it.head == head }
            ?: drawingAt(size, head).also { drawing = it }
        drawRect(fill)
        drawPath(drawing.cut, cut)
        drawing.dots.forEach { (diameter, points) ->
            drawPoints(points, PointMode.Points, dots, diameter, StrokeCap.Round)
        }
        // Not drawText, which clips a cut title's last line below the letters that reach under it
        translate(drawing.textAt.x, drawing.textAt.y) {
            drawing.text.multiParagraph.paint(drawContext.canvas, letters)
        }
    }

    private fun drawingAt(size: Size, head: Int): Drawing {
        val small = size.minDimension < with(density) { SmallCover.toPx() }
        // A part of the picture, so its size follows the cover's and not the text size setting
        val measurer = TextMeasurer(fonts, languages, Density(density.density), direction, cacheSize = 0)
        val dots = if (small) emptyList() else cornerDots(size, with(density) { DotSpacing.toPx() })
        val cut = CUTS[title.text.hashCode().mod(CUTS.size)].on(size)
        if (small || lettering !is CoverLettering.Title) {
            val letter = measurer.measure(
                initial,
                style.sized(size.minDimension * LETTER_SIZE),
                maxLines = 1,
            )
            val at = Offset((size.width - letter.size.width) / 2, (size.height - letter.size.height) / 2)
            return Drawing(size, head, cut, dots, letter, at)
        }
        val top = maxOf(size.height * TITLE_TOP, head.toFloat())
        val foot = maxOf(size.height * TITLE_FOOT, with(density) { lettering.foot.toPx() })
        val text = measurer.fit(title, Size(size.width * TITLE_WIDTH, size.height - top - foot), size.minDimension)
        return Drawing(size, head, cut, dots, text, Offset(size.width * TITLE_START, top))
    }

    /**
     * The [title] in the largest size that keeps its words whole and all of it inside the [room]. The smallest follows
     * the text size setting, and only a word that would break takes a smaller one. A title with a word too long even
     * for that is set in a middle size, and one too long for the room in the smallest and cut.
     */
    private fun TextMeasurer.fit(title: AnnotatedString, room: Size, cover: Float): TextLayoutResult {
        val width = room.width.roundToInt()
        val constraints = Constraints(minWidth = width, maxWidth = width)
        val broken = cover * LARGEST_BROKEN_TITLE
        val smallest = with(density) { SmallestTitle.toPx() * fontScale }.coerceAtMost(broken)
        val (larger, smaller) = TITLE_SIZES.map { it * cover }.filter { it != smallest }.partition { it > smallest }
        val layouts = (larger + smallest).associateWith { measure(title, style.sized(it), constraints = constraints) }
        val rescued = if (layouts.getValue(smallest).breaksWord()) {
            smaller.associateWith { measure(title, style.sized(it), constraints = constraints) }
        } else {
            emptyMap()
        }
        val fitting = (layouts + rescued).filterValues { it.size.height <= room.height }
        return fitting.values.firstOrNull { !it.breaksWord() }
            ?: fitting.entries.firstOrNull { (size, _) -> size <= broken }?.value
            ?: measure(
                text = title,
                style = style.sized(smallest),
                overflow = TextOverflow.Ellipsis,
                maxLines = (room.height / (smallest * heavyLineHeight(title))).toInt().coerceAtLeast(1),
                constraints = constraints,
            )
    }

    private fun TextStyle.sized(pixels: Float) = copy(fontSize = with(Density(density.density)) { pixels.toSp() })
}

private class Drawing(
    val size: Size,
    val head: Int,
    val cut: Path,
    val dots: List<Pair<Float, List<Offset>>>,
    val text: TextLayoutResult,
    val textAt: Offset,
)

/** Printer's dots growing toward the bottom right corner, grouped by how wide they are. */
private fun cornerDots(area: Size, spacing: Float): List<Pair<Float, List<Offset>>> {
    val step = spacing * DIAGONAL_STEP
    val points = buildList {
        for (row in 0..(area.height / step).toInt()) {
            for (column in row % 2..(area.width / step).toInt() step 2) add(Offset(column * step, row * step))
        }
    }
    return points
        .groupBy { ((it.x / area.width + it.y / area.height - 1) * DOT_SIZES).toInt() }
        .filterKeys { it > 0 }
        .map { (level, dots) -> spacing * LARGEST_DOT * level / DOT_SIZES to dots }
}

/** A part of the cover cut off by a straight line, its corners in shares of the cover's width and height. */
private class Cut(private vararg val corners: Pair<Float, Float>) {
    fun on(size: Size) = Path().apply {
        corners.forEachIndexed { index, (x, y) ->
            if (index == 0) moveTo(x * size.width, y * size.height) else lineTo(x * size.width, y * size.height)
        }
        close()
    }
}

private val CUTS = listOf(
    Cut(0f to 0.62f, 1f to 0.38f, 1f to 1f, 0f to 1f),
    Cut(0f to 0.4f, 1f to 0.7f, 1f to 1f, 0f to 1f),
    Cut(0.58f to 0f, 1f to 0f, 1f to 1f, 0.3f to 1f),
    Cut(0f to 0f, 0.36f to 0f, 0.64f to 1f, 0f to 1f),
    Cut(0f to 0f, 1f to 0f, 1f to 0.22f, 0f to 0.44f),
    Cut(0f to 0f, 1f to 0f, 1f to 0.52f, 0f to 0.24f),
)
private const val CUT_STRENGTH = 0.1f

private const val DOT_ALPHA = 0.22f
private const val DOT_SIZES = 8
private const val LARGEST_DOT = 0.8f

// Rows of a grid turned by 45° are half a diagonal apart
private const val DIAGONAL_STEP = 0.7071f

// Sizes in shares of the cover's shorter side
private const val LETTER_SIZE = 0.52f
private val TITLE_SIZES = listOf(0.25f, 0.22f, 0.19f, 0.165f, 0.14f, 0.125f)

private const val LARGEST_BROKEN_TITLE = 0.165f

private const val TITLE_START = 0.08f
private const val TITLE_WIDTH = 0.86f
private const val TITLE_TOP = 0.14f
private const val TITLE_FOOT = 0.05f

private val SmallCover = 60.dp
private val SmallestTitle = 11.dp
