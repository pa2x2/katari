package app.katari.entry.interactions.book.document.reader.position

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextLayoutResult
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentPosition
import app.katari.entry.interactions.book.document.reader.BookDocumentSection
import app.katari.entry.interactions.book.document.reader.BookDocumentTextPresentation
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerItem
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerLocation
import app.katari.entry.interactions.book.document.reader.BookDocumentVisibleItemLayout
import app.katari.entry.interactions.book.document.reader.resolveViewerItem
import tachiyomi.domain.entry.model.EntryChapter

/** Actual visible text lines, measured where the block-based reading-progress estimator only interpolates. */
internal class BookDocumentViewportGeometry {
    var viewport by mutableStateOf<LayoutCoordinates?>(null)
    val texts = mutableStateMapOf<String, BookDocumentViewportText>()

    /**
     * What starts the viewport: its first line, or the picture above that line while at least half of it is in view.
     * [layouts] are the items in view, of all [dataset] holds.
     */
    fun firstLocation(
        dataset: List<BookDocumentViewerItem<EntryChapter>>,
        layouts: List<BookDocumentVisibleItemLayout>,
        viewportStartOffset: Int,
        includeViewportEnd: Boolean = false,
    ): BookDocumentViewerLocation<EntryChapter>? {
        val viewport = viewport?.takeIf { it.isAttached } ?: return null
        val items = layouts.mapNotNull { it.resolveViewerItem(dataset) }
        val visibleTexts = texts.values.mapNotNull { text ->
            val belongsToVisibleBlock = items.any { item ->
                item is BookDocumentViewerItem.Block && item.section.key == text.sectionKey &&
                    text.logicalStart in item.content.logicalStart until item.content.logicalEndExclusive
            }
            if (!belongsToVisibleBlock) return@mapNotNull null
            val top = text.topIn(viewport) ?: return@mapNotNull null
            val layout = text.layout ?: return@mapNotNull null
            if (top + layout.size.height <= 0 || top >= viewport.size.height) return@mapNotNull null
            Triple(text, top, layout)
        }
        val first = layouts.firstNotNullOfOrNull { layout ->
            (layout.resolveViewerItem(dataset) as? BookDocumentViewerItem.Block)?.let { layout to it }
        }
        val picture = first?.takeIf { (layout, block) ->
            block.content.content.startsWithPicture() && layout.offset + layout.size / 2 >= viewportStartOffset
        }?.second
        val (section, position) = if (picture != null) {
            picture.section to BookDocumentPosition(picture.content.id, 0)
        } else {
            val (text, top, layout) = visibleTexts.minByOrNull { it.second } ?: return null
            val section = items.asSequence().filterIsInstance<BookDocumentViewerItem.Block<EntryChapter>>()
                .firstOrNull { it.section.key == text.sectionKey }?.section ?: return null
            val line = layout.getLineForVerticalPosition((-top).coerceAtLeast(0f))
            val displayOffset = layout.getLineStart(line)
            val sourceOffset = displayOffset - text.presentation.insertedOffsets.count { it < displayOffset }
            section to section.document.document.positionAtLogicalOffset(text.logicalStart + sourceOffset)
        }
        val document = section.document.document
        val endProgression = if (includeViewportEnd) {
            visibleTexts.filter { it.first.sectionKey == section.key }.maxByOrNull { it.second }?.let { last ->
                val (lastText, lastTop, lastLayout) = last
                val lastLine = lastLayout.getLineForVerticalPosition((viewport.size.height - lastTop).coerceAtLeast(0f))
                val displayEnd = lastLayout.getLineEnd(lastLine)
                val sourceEnd = displayEnd - lastText.presentation.insertedOffsets.count { it < displayEnd }
                document.progressionAt(document.positionAtLogicalOffset(lastText.logicalStart + sourceEnd))
            }
        } else {
            null
        }
        return BookDocumentViewerLocation(
            section,
            position,
            document.progressionAt(position),
            viewportEndProgression = endProgression,
        )
    }

    fun lineTop(section: BookDocumentSection<EntryChapter>, position: BookDocumentPosition): Float? {
        val viewport = viewport?.takeIf { it.isAttached } ?: return null
        val absolute = section.document.document.logicalOffset(position) ?: return null
        return texts.values.firstNotNullOfOrNull { text ->
            if (text.sectionKey != section.key) return@firstNotNullOfOrNull null
            val layout = text.layout ?: return@firstNotNullOfOrNull null
            val length = text.presentation.text.length - text.presentation.insertedOffsets.size
            val offset = absolute - text.logicalStart
            if (offset !in 0..length) return@firstNotNullOfOrNull null
            val top = text.topIn(viewport) ?: return@firstNotNullOfOrNull null
            top + layout.getLineTop(layout.getLineForOffset(text.presentation.start(offset)))
        }
    }
}

private fun BookDocumentBlockContent.startsWithPicture(): Boolean = when (this) {
    is BookDocumentBlockContent.Figure -> true
    is BookDocumentBlockContent.SideBySide -> items.first().body.blocks.firstOrNull()?.content?.startsWithPicture() ==
        true
    else -> false
}

internal class BookDocumentViewportText(
    val sectionKey: String,
    val logicalStart: Int,
    val presentation: BookDocumentTextPresentation,
) {
    var layout by mutableStateOf<TextLayoutResult?>(null)
    private var coordinates: LayoutCoordinates? = null
    private var placementRevision by mutableIntStateOf(0)

    fun placed(value: LayoutCoordinates) {
        coordinates = value
        placementRevision++
    }

    fun topIn(viewport: LayoutCoordinates): Float? {
        // A scroll changes the transform without replacing LayoutCoordinates. Observe completed
        // placement so a restore cannot publish geometry from the frame before scrollToItem.
        val _ = placementRevision
        val coordinates = coordinates?.takeIf { it.isAttached } ?: return null
        return viewport.localPositionOf(coordinates, Offset.Zero).y
    }
}

internal val LocalBookDocumentViewportGeometry = staticCompositionLocalOf<BookDocumentViewportGeometry?> { null }
