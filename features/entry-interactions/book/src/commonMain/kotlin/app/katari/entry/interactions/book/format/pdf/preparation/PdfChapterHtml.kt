package app.katari.entry.interactions.book.format.pdf.preparation

import app.katari.core.pdf.page.PdfLinkDestination
import app.katari.entry.interactions.book.format.pdf.block.PdfBlock
import app.katari.entry.interactions.book.format.pdf.block.PdfHyphenation
import app.katari.entry.interactions.book.format.pdf.block.PdfPictureBlock
import app.katari.entry.interactions.book.format.pdf.block.PdfTextBlock
import app.katari.entry.interactions.book.format.pdf.page.MAX_CODE_COLUMNS
import app.katari.entry.interactions.book.format.pdf.page.PdfLine
import app.katari.entry.interactions.book.format.pdf.page.PdfPicture
import app.katari.entry.interactions.book.format.pdf.page.PdfTextMeasures
import app.katari.entry.interactions.book.format.pdf.page.PdfTextShift
import app.katari.entry.interactions.book.format.pdf.page.PdfTextStyle
import app.katari.entry.interactions.book.format.pdf.resource.PdfPictureId
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import kotlin.math.roundToInt

/** Writes a chapter the way a plain EPUB would have it, for the pipeline both formats share. */
internal class PdfChapterHtml(
    private val measures: PdfTextMeasures,
    private val hyphenation: PdfHyphenation,
    private val anchors: PdfAnchors,
) {
    fun write(blocks: List<PdfBlock>): String {
        val document = Document.createShell("")
        document.outputSettings().prettyPrint(false)
        blocks.forEach { block ->
            when (block) {
                is PdfPictureBlock -> document.body().appendPicture(block.picture)
                is PdfTextBlock -> document.body().appendText(block)
            }
        }
        return document.outerHtml()
    }

    private fun Element.appendPicture(picture: PdfPicture) {
        val parent = anchors.of(picture).fold(this) { element, anchor -> element.appendElement("div").id(anchor) }
        parent.appendElement("figure").appendElement("img")
            .attr("src", PdfPictureId(picture.pageIndex, picture.index).toString())
            .attr("width", (picture.right - picture.left).toCssPixels())
            .attr("height", (picture.bottom - picture.top).toCssPixels())
    }

    private fun Element.appendText(block: PdfTextBlock) {
        val element = when (block.kind) {
            PdfTextBlock.Kind.HEADING -> appendElement("h${headingLevel(block.size)}")
            PdfTextBlock.Kind.CODE -> {
                appendElement("pre").appendElement("code").appendCode(block.lines)
                return
            }
            else -> appendElement("p")
        }
        if (block.isCentred) element.attr("style", "text-align: center")
        val target = if (block.kind == PdfTextBlock.Kind.NOTE) element.appendElement("small") else element
        target.appendLines(
            block.lines,
            keptEnds = if (block.kind == PdfTextBlock.Kind.HEADING) emptySet() else block.keptLineEnds,
        )
    }

    private fun headingLevel(size: Float): Int = when (size / measures.bodySize) {
        in 1.8f..Float.MAX_VALUE -> 1
        in 1.45f..1.8f -> 2
        in 1.2f..1.45f -> 3
        else -> 4
    }

    private fun Element.appendLines(lines: List<PdfLine>, keptEnds: Set<Int>) {
        var open: Pair<PdfTextStyle, Element>? = null
        fun append(text: String, style: PdfTextStyle) {
            val target = open?.takeIf { it.first == style }?.second ?: appendStyled(style).also { open = style to it }
            target.appendText(text)
        }
        lines.forEachIndexed { index, line ->
            anchors.of(line).forEach {
                appendElement("a").id(it)
                open = null
            }
            val next = lines.getOrNull(index + 1)
            line.runs.forEachIndexed { position, run ->
                val isLast = position == line.runs.lastIndex
                val end = if (isLast && next != null && index !in keptEnds) line.endBefore(next) else LineEnd.NONE
                append(if (end == LineEnd.DROPS_HYPHEN) run.text.dropLast(1) else run.text, run.style)
                if (end == LineEnd.SPACE && next != null) {
                    // Between two runs of the same style, a space of that style keeps a link or underline whole.
                    append(" ", if (next.runs.first().style == run.style) run.style else PdfTextStyle())
                }
            }
            if (index in keptEnds) {
                appendElement("br")
                open = null
            }
        }
    }

    private fun Element.appendCode(lines: List<PdfLine>) {
        val left = lines.minOf(PdfLine::left)
        val steps = lines.zipWithNext { line, next -> next.baseline - line.baseline }
        val step = steps.filter { it > 0 }.minOrNull()
        lines.forEachIndexed { index, line ->
            anchors.of(line).forEach { appendElement("a").id(it) }
            val characterWidth = (line.right - line.left) / line.text.length
            val indent = ((line.left - left) / characterWidth).roundToInt().coerceIn(0, MAX_CODE_COLUMNS)
            appendText(" ".repeat(indent))
            line.runs.forEach { run -> appendStyled(run.style.copy(isMonospaced = false)).appendText(run.text) }
            if (index < lines.lastIndex) {
                val lineEnds = if (step == null) 1 else (steps[index] / step).roundToInt().coerceAtLeast(1)
                appendText("\n".repeat(lineEnds))
            }
        }
    }

    private fun Element.appendStyled(style: PdfTextStyle): Element {
        var element = this
        style.link?.let(anchors::toHref)?.let { href ->
            element = element.appendElement("a").attr("href", href)
            // Opens a note over the page instead of leaving it, as the notes of an EPUB do.
            if (style.shift == PdfTextShift.RAISED && style.link is PdfLinkDestination.InDocument) {
                element.attr("role", "doc-noteref")
            }
        }
        if (style.isBold) element = element.appendElement("b")
        if (style.isItalic) element = element.appendElement("i")
        if (style.isMonospaced) element = element.appendElement("code")
        return when (style.shift) {
            PdfTextShift.NONE -> if (element === this) appendElement("span") else element
            PdfTextShift.RAISED -> element.appendElement("sup")
            PdfTextShift.LOWERED -> element.appendElement("sub")
        }
    }

    private enum class LineEnd { NONE, SPACE, DROPS_HYPHEN }

    private fun PdfLine.endBefore(next: PdfLine): LineEnd = when {
        text.endsWith(SOFT_HYPHEN) || hyphenation.isDivision(text, next.text) -> LineEnd.DROPS_HYPHEN
        text.last() in DASHES && text.getOrNull(text.length - 2)?.isWhitespace() == false -> LineEnd.NONE
        text.last().isSetWithoutSpaces() && next.text.first().isSetWithoutSpaces() -> LineEnd.NONE
        else -> LineEnd.SPACE
    }

    private fun Char.isSetWithoutSpaces(): Boolean = when (Character.UnicodeScript.of(code)) {
        Character.UnicodeScript.HAN,
        Character.UnicodeScript.HIRAGANA,
        Character.UnicodeScript.KATAKANA,
        -> true
        else -> Character.UnicodeBlock.of(this) in CJK_PUNCTUATION
    }

    private fun Float.toCssPixels(): String = (this * CSS_PIXELS_PER_POINT).roundToInt().toString()

    private companion object {
        const val SOFT_HYPHEN = '\u00AD'
        const val CSS_PIXELS_PER_POINT = 96f / 72f
        const val DASHES = "-‐—"
        val CJK_PUNCTUATION = setOf(
            Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION,
            Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS,
        )
    }
}
