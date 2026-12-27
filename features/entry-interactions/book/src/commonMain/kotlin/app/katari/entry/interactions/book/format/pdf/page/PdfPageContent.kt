package app.katari.entry.interactions.book.format.pdf.page

import app.katari.core.pdf.page.PdfPage
import app.katari.core.pdf.page.PdfPageSpace

internal data class PdfPageContent(
    val index: Int,
    val space: PdfPageSpace,
    val lines: List<PdfLine>,
    val pictures: List<PdfPicture>,
    /** How many characters the file draws without saying which they are. */
    val unreadableCharacters: Int,
) {
    /**
     * The lines in the order the file draws them, with each picture after the last line above it. The file may draw its
     * pictures at any time.
     */
    fun itemsInReadingOrder(): List<PdfPageItem> {
        val items = lines.toMutableList<PdfPageItem>()
        pictures.sortedBy(PdfPicture::top).forEach { picture ->
            val above = items.indexOfLast { it.overlapsAcross(picture) && it.bottom <= picture.top + it.slack }
            val below = items.indexOfFirst { it.overlapsAcross(picture) && it.top >= picture.bottom - it.slack }
            items.add(if (above >= 0) above + 1 else below.takeIf { it >= 0 } ?: items.size, picture)
        }
        return items
    }

    private val PdfPageItem.slack: Float get() = if (this is PdfLine) size / 2 else 1f
}

internal fun PdfPage.readContent(index: Int): PdfPageContent {
    val lines = readLines(index)
    // Scans with recognised text, and pages with a drawn background, have a picture behind all of their text.
    val hasText = lines.sumOf { it.text.length } > MIN_TEXT_OVER_BACKGROUND
    return PdfPageContent(
        index = index,
        space = space,
        lines = lines,
        pictures = pictures.mapIndexed { position, area -> PdfPicture(index, position, area) }.filter { picture ->
            val width = picture.right - picture.left
            val height = picture.bottom - picture.top
            minOf(width, height) >= MIN_PICTURE_SIDE &&
                !(hasText && width * height > space.width * space.height * MIN_BACKGROUND_SHARE)
        },
        unreadableCharacters = (0 until text.size).count { text.font(it) != null && text.codePoint(it).isUnreadable() },
    )
}

private const val MIN_TEXT_OVER_BACKGROUND = 100
private const val MIN_BACKGROUND_SHARE = 0.8f

/** In points. Smaller ones are bullets, rules and other decoration. */
private const val MIN_PICTURE_SIDE = 16f
