package app.katari.entry.interactions.book.document.reader.paging

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.reader.BOOK_DOCUMENT_BASE_TEXT_SIZE_SP
import app.katari.entry.interactions.book.document.reader.BookDocumentTypography
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerItem
import app.katari.entry.interactions.book.document.reader.blockSpacing
import app.katari.entry.interactions.book.document.reader.box.boxedContentWidthPx
import app.katari.entry.interactions.book.document.reader.box.boxedVerticalPx
import app.katari.entry.interactions.book.document.reader.box.hangingRoomEm
import app.katari.entry.interactions.book.document.reader.floats.floatContentWidthPx
import app.katari.entry.interactions.book.document.reader.measureBookDocumentText
import app.katari.presentation.kit.theme.KatariTheme
import kotlinx.coroutines.Dispatchers
import tachiyomi.domain.entry.model.EntryChapter

/** Retains only geometry, without composing hidden selectable text for every candidate page break. */
internal class BookDocumentPageTextMeasurer(
    private val textMeasurer: TextMeasurer,
    private val density: Density,
    private val typography: BookDocumentTypography,
    private val sectionFonts: Map<String, Map<String, FontFamily>>,
    private val publisherStyles: Boolean,
) {
    val dispatcher = Dispatchers.Default.limitedParallelism(1)
    private var measuredWidth = -1
    private val measurements = mutableMapOf<String, Measurement>()

    fun retain(items: List<BookDocumentViewerItem<EntryChapter>>, width: Int) {
        if (measuredWidth != width) measurements.clear()
        measuredWidth = width
        val retained = items.associateBy { it.key }
        measurements.values.removeAll { retained[it.item.key] !== it.item }
    }

    fun measure(fragment: BookDocumentPageFragment): Pair<Int, List<Int>> {
        // Fragment/section data-class hashes traverse the entire publication. Geometry is owned
        // by the retained row identity and its source range, not a deep document hash.
        val key = "${fragment.key}:${fragment.firstOnPage}:${fragment.lastOnPage}"
        measurements[key]?.takeIf { it.item === fragment.item }?.let { return it.geometry }
        val geometry = measureText(fragment)
        measurements[key] = Measurement(fragment.item, geometry)
        return geometry
    }

    private fun measureText(fragment: BookDocumentPageFragment): Pair<Int, List<Int>> {
        val item = fragment.item as BookDocumentViewerItem.Block
        val typography = typography.forChapter(item.section)
        val block = fragment.renderedTextBlock()
        val source = item.section.document.document.content.text
        val text = source.substring(block.logicalStart, block.logicalEndExclusive)
        val textScale = typography.textScale
        val emDp = BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * textScale
        val blockIndex = item.section.viewerBlockIndex(item.content.id)
        val slices = if (publisherStyles) {
            item.section.boxIndex.slices(
                blockIndex = blockIndex,
                startsBlock = fragment.start == 0,
                endsBlock = fragment.end == item.content.logicalLength,
            )
        } else {
            emptyList()
        }
        val fonts = sectionFonts[item.section.key].orEmpty()
        return with(density) {
            val quotePadding = if (block.role.kind ==
                BookDocumentBlockKind.QUOTE
            ) {
                KatariTheme.spacing.m.roundToPx()
            } else {
                0
            }
            val rowWidth = measuredWidth - typography.blockInset.roundToPx() * 2
            val float = block.style.flow.float
            val boxedWidth = if (float != null) {
                floatContentWidthPx(float, slices, item.section.boxIndex.ownBoxCount(blockIndex), rowWidth, emDp)
            } else {
                boxedContentWidthPx(slices, rowWidth, emDp)
            }
            val width = (boxedWidth - quotePadding).coerceAtLeast(0)
            val measured = textMeasurer.measureBookDocumentText(
                block,
                text,
                fonts,
                typography,
                width,
                continuesParagraph = fragment.start > 0,
                hangingRoom = (slices.hangingRoomEm(block) * emDp).dp.toSp(),
            )
            val layout = measured.layout
            val spacing = typography.blockSpacing(
                block = item.content,
                previous = item.section.document.blocks.getOrNull(blockIndex - 1),
                cutAbove = fragment.firstOnPage || fragment.start > 0,
                cutBelow = fragment.lastOnPage || fragment.end < item.content.logicalLength,
            )
            val height = layout.size.height + boxedVerticalPx(slices, emDp) +
                spacing.top(textScale).roundToPx() + spacing.bottom(textScale).roundToPx()
            val skipped = block.logicalStart - item.content.logicalStart - fragment.start
            val ends = (0 until layout.lineCount).map(measured::sourceLineEnd)
                .filter { it > 0 }.distinct().map { it + skipped }
            height to ends
        }
    }

    private class Measurement(
        val item: BookDocumentViewerItem<EntryChapter>,
        val geometry: Pair<Int, List<Int>>,
    )
}
