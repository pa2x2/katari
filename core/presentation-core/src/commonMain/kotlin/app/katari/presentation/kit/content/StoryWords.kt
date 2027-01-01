package app.katari.presentation.kit.content

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.StoryScriptFonts
import app.katari.presentation.kit.theme.color
import app.katari.presentation.kit.theme.hasWidthToSet
import app.katari.presentation.kit.theme.storyFontFamily
import app.katari.presentation.kit.theme.storyScriptFonts
import app.katari.presentation.kit.theme.titleLineHeight

/**
 * A ranked list on a shared story page where a word's height is its share, such as the genres of a statistics recap.
 * Each word's letters are set narrower or wider to fill the line, so a long name is as tall as its share asks. When one
 * is too long even at its narrowest the whole list gets smaller, so the heights still compare.
 *
 * @param shares how much each of [words] took, the most first. Only how they compare matters.
 * @param wordModifier for the word at an index, such as its entrance.
 */
@Composable
fun StoryWords(
    words: List<String>,
    shares: List<Float>,
    modifier: Modifier = Modifier,
    wordModifier: @Composable (Int) -> Modifier = { Modifier },
) {
    val measurer = rememberTextMeasurer()
    val scripts = storyScriptFonts()
    val faces = WIDTHS.map { storyFontFamily(WEIGHT, it, OPTICAL_SIZE) }
    val lead = LocalContentColor.current
    val rest = ContentTone.Secondary.color(lead)
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val laid = remember(words, shares, faces, width, height, density) {
            StoryWordSetting(measurer, faces, scripts, density).set(words, shares, width, height)
        }
        Column {
            words.forEachIndexed { index, word ->
                val setting = laid[index]
                Spacer(
                    wordModifier(index)
                        .fillMaxWidth()
                        .height(with(density) { setting.lineHeight.toDp() })
                        .semantics { text = AnnotatedString(word) }
                        .drawBehind {
                            // The nearest width there is a face for comes out a little off; the rest is stretched.
                            val at = fromStart(
                                x = 0f,
                                y = (setting.lineHeight - setting.layout.size.height) / 2f,
                                width = setting.layout.size.width * setting.stretch,
                            )
                            scale(setting.stretch, 1f, pivot = Offset(at.x, 0f)) {
                                drawText(setting.layout, color = if (index == 0) lead else rest, topLeft = at)
                            }
                        },
                )
            }
        }
    }
}

private class StoryWord(val layout: TextLayoutResult, val lineHeight: Float, val stretch: Float)

private class StoryWordSetting(
    private val measurer: TextMeasurer,
    private val faces: List<FontFamily>,
    private val scripts: StoryScriptFonts,
    private val density: Density,
) {
    fun set(words: List<String>, shares: List<Float>, width: Int, height: Int): List<StoryWord> {
        val tallest = with(density) { (if (words.size == 1) SINGLE_HEIGHT else TALLEST).toPx() }
        val shortest = with(density) { LEAST_HEIGHT.toPx() }
        val readable = with(density) { LEAST_READABLE.toPx() }
        val line = words.maxOf { titleLineHeight(it, LINE_HEIGHT) }
        val scale = minOf(tallest / shares.max(), height / line / shares.sum())
        val heights = shares.map { maxOf(shortest, it * scale) }
        val smaller = words.indices.minOf { index ->
            val narrowest = measure(words[index], heights[index], faces.first())
            minOf(1f, width / narrowest.size.width.toFloat())
        }.coerceAtLeast(LEAST_SCALE)
        return words.mapIndexed { index, word -> fill(word, maxOf(heights[index] * smaller, readable), width, line) }
    }

    private fun fill(word: String, size: Float, width: Int, line: Float): StoryWord {
        // A Japanese or Arabic name keeps its letters' shape.
        val stretches = word.hasWidthToSet()
        val layout = if (stretches) widestWithin(word, size, width) else measure(word, size, faces.first())
        val fit = width / layout.size.width.toFloat()
        return when {
            fit < 1f -> StoryWord(measure(word, size * fit, faces.first()), size * line, stretch = 1f)
            stretches -> StoryWord(layout, size * line, stretch = fit.coerceAtMost(MOST_STRETCH))
            else -> StoryWord(layout, size * line, stretch = 1f)
        }
    }

    private fun widestWithin(word: String, size: Float, width: Int): TextLayoutResult {
        var fits = 0
        var tooWide = faces.size
        var best = measure(word, size, faces.first())
        while (tooWide - fits > 1) {
            val middle = (fits + tooWide) / 2
            val layout = measure(word, size, faces[middle])
            if (layout.size.width <= width) {
                fits = middle
                best = layout
            } else {
                tooWide = middle
            }
        }
        return best
    }

    private fun measure(word: String, size: Float, face: FontFamily): TextLayoutResult = measurer.measure(
        scripts.set(word),
        TextStyle(
            fontFamily = face,
            fontWeight = FontWeight(WEIGHT),
            fontSize = size.toSp(),
            textDirection = TextDirection.Content,
        ),
        softWrap = false,
        maxLines = 1,
        density = density,
    )

    private fun Float.toSp(): TextUnit = with(density) { this@toSp.toSp() }
}

private const val WEIGHT = 900
private const val OPTICAL_SIZE = 100f
private val WIDTHS = listOf(25f, 32f, 40f, 50f, 62f, 75f, 90f, 105f, 120f, 135f, 151f)
private const val LINE_HEIGHT = 0.98f

/** How far past its face's width a word is stretched: no more than the widest gap between two faces needs. */
private const val MOST_STRETCH = 1.12f
private const val LEAST_SCALE = 0.45f

/** How tall the first word is at most: above others, and alone. */
private val TALLEST = 112.dp
private val SINGLE_HEIGHT = 170.dp
private val LEAST_HEIGHT = 20.dp
private val LEAST_READABLE = 15.dp
