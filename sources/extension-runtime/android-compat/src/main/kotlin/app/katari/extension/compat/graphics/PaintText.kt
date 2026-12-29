package app.katari.extension.compat.graphics

import android.graphics.Paint
import android.graphics.Typeface
import android.text.Spanned
import android.text.TextLine
import android.text.TextPaint
import android.text.style.CharacterStyle
import android.text.style.MetricAffectingSpan
import com.ibm.icu.text.BreakIterator
import java.awt.Font
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.font.LineMetrics
import java.awt.font.TextAttribute
import java.awt.font.TextLayout
import java.awt.font.TextMeasurer
import java.awt.font.TransformAttribute
import java.awt.geom.AffineTransform
import java.text.AttributedString
import java.text.Bidi

/**
 * How text looks in a [Paint]: the one way text is measured, broken into lines and drawn here, so all three agree.
 *
 * Java's text layout sets it, in the paint's typeface and, for characters that lacks, in the system's fonts, as Android
 * falls back to its own. A tab is as wide as a space.
 */
object PaintText {

    // Smooth glyphs at exact positions, as Android's, whatever they are drawn into
    private val context = FontRenderContext(
        null,
        RenderingHints.VALUE_TEXT_ANTIALIAS_ON,
        RenderingHints.VALUE_FRACTIONALMETRICS_ON,
    )

    /** [text] on one line. Java can't lay out no text at all, so [text] is never empty. */
    @JvmStatic
    fun layout(text: String, paint: Paint): TextLayout {
        val attributed = withoutTabs(text).apply { style(text, 0, text.length, paint) }
        val bidiFlags = when (paint.bidiFlags) {
            Paint.BIDI_LTR, Paint.BIDI_FORCE_LTR -> Bidi.DIRECTION_LEFT_TO_RIGHT
            Paint.BIDI_RTL, Paint.BIDI_FORCE_RTL -> Bidi.DIRECTION_RIGHT_TO_LEFT
            Paint.BIDI_DEFAULT_RTL -> Bidi.DIRECTION_DEFAULT_RIGHT_TO_LEFT
            else -> Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT
        }
        val runDirection = when {
            Bidi(text, bidiFlags).baseIsLeftToRight() -> TextAttribute.RUN_DIRECTION_LTR
            else -> TextAttribute.RUN_DIRECTION_RTL
        }
        attributed.addAttribute(TextAttribute.RUN_DIRECTION, runDirection)
        return TextLayout(attributed.iterator, context)
    }

    @JvmStatic
    fun advance(text: String, paint: Paint): Float = if (text.isEmpty()) 0f else layout(text, paint).advance

    @JvmStatic
    fun metrics(paint: Paint): LineMetrics = fonts(paint).first().getLineMetrics("", context)

    @JvmStatic
    fun hasGlyph(text: String, paint: Paint): Boolean {
        val fonts = typeface(paint).fonts
        return text.isNotEmpty() && text.codePoints().allMatch { char -> fonts.any { it.canDisplay(char) } }
    }

    /**
     * Where the lines of a paragraph end that is broken to be at most [width] wide, [runs] being its styles from its own
     * start. Breaks where Android does, by ICU's rules, and inside a word only where it is wider than a line.
     */
    @JvmStatic
    fun lineEnds(paragraph: String, runs: List<StyledRun>, width: Int): List<Int> {
        val attributed = withoutTabs(paragraph)
        runs.forEach { attributed.style(paragraph, it.start, it.end, it.paint) }
        val measurer = TextMeasurer(attributed.iterator, context)
        val breaks = BreakIterator.getLineInstance()
        breaks.setText(paragraph)
        return buildList {
            var start = 0
            while (start < paragraph.length) {
                val oneCharacter = paragraph.offsetByCodePoints(start, 1)
                var fitting = measurer.getLineBreakIndex(start, width.toFloat()).coerceAtLeast(oneCharacter)
                // The spaces that end a line may reach over its edge
                while (fitting < paragraph.length && TextLine.isLineEndSpace(paragraph[fitting])) fitting++
                start = when {
                    fitting == paragraph.length || breaks.isBoundary(fitting) -> fitting
                    else -> breaks.preceding(fitting).takeIf { it > start } ?: fitting
                }
                add(start)
            }
        }
    }

    /**
     * The runs of [text] from [start] to [end] that look the same, with [paint] as the spans there change it: as they
     * change it to draw, or only what they change of the text's size.
     */
    @JvmStatic
    fun runs(text: CharSequence, start: Int, end: Int, paint: TextPaint, drawing: Boolean): List<StyledRun> {
        val spanned = text as? Spanned
        return buildList {
            var from = start
            while (from < end) {
                val to = spanned?.nextSpanTransition(from, end, CharacterStyle::class.java) ?: end
                val styled = TextPaint().apply { set(paint) }
                spanned?.getSpans(from, to, CharacterStyle::class.java).orEmpty()
                    .filter { spanned!!.getSpanStart(it) < spanned.getSpanEnd(it) }
                    .forEach { span ->
                        if (drawing) {
                            span.updateDrawState(styled)
                        } else if (span is MetricAffectingSpan) {
                            span.updateMeasureState(styled)
                        }
                    }
                add(StyledRun(from, to, styled))
                from = to
            }
        }
    }

    private fun withoutTabs(text: String) = AttributedString(text.replace('\t', ' '))

    private fun AttributedString.style(text: String, start: Int, end: Int, paint: Paint) {
        // Java takes these two from the text, not from its font
        if (paint.isUnderlineText) {
            addAttribute(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON, start, end)
        }
        if (paint.isStrikeThruText) {
            addAttribute(TextAttribute.STRIKETHROUGH, TextAttribute.STRIKETHROUGH_ON, start, end)
        }
        val fonts = fonts(paint)
        var fontStart = start
        var font = fonts.first()
        var index = start
        while (index < end) {
            val char = text.codePointAt(index)
            val next = when {
                // Belongs to the character before it, whose font shapes the two together
                index > start && char.joinsPrevious() -> font
                else -> fonts.firstOrNull { it.canDisplay(char) } ?: fonts.first()
            }
            if (next !== font && index > fontStart) {
                addAttribute(TextAttribute.FONT, font, fontStart, index)
                fontStart = index
            }
            font = next
            index += Character.charCount(char)
        }
        addAttribute(TextAttribute.FONT, font, fontStart, end)
    }

    private fun Int.joinsPrevious(): Boolean = when (Character.getType(this).toByte()) {
        Character.NON_SPACING_MARK,
        Character.ENCLOSING_MARK,
        Character.COMBINING_SPACING_MARK,
        Character.FORMAT,
        Character.CONTROL,
        -> true
        else -> false
    }

    private fun typeface(paint: Paint): Typeface = paint.typeface ?: Typeface.DEFAULT

    private fun fonts(paint: Paint): List<Font> {
        val attributes = buildMap {
            put(TextAttribute.SIZE, paint.textSize)
            // On unless turned off on Android, and the other way round in Java; spaced letters don't join
            put(TextAttribute.KERNING, TextAttribute.KERNING_ON)
            if (paint.letterSpacing == 0f) put(TextAttribute.LIGATURES, TextAttribute.LIGATURES_ON)
            if (paint.isFakeBoldText) put(TextAttribute.WEIGHT, TextAttribute.WEIGHT_BOLD)
            if (paint.letterSpacing != 0f) put(TextAttribute.TRACKING, paint.letterSpacing)
            if (paint.textScaleX != 1f || paint.textSkewX != 0f) {
                val shape = AffineTransform(paint.textScaleX, 0f, paint.textSkewX, 1f, 0f, 0f)
                put(TextAttribute.TRANSFORM, TransformAttribute(shape))
            }
        }
        return typeface(paint).fonts.map { it.deriveFont(attributes) }
    }
}

/** The characters from [start] to [end] of a text, all in the same [paint]. */
class StyledRun(val start: Int, val end: Int, val paint: TextPaint)
