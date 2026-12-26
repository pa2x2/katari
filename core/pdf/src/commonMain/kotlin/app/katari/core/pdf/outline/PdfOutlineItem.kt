package app.katari.core.pdf.outline

import app.katari.core.pdf.pdfium.PdfiumNative

/** An entry of the contents list; [target] is null for one that leads nowhere in the file. */
data class PdfOutlineItem(
    val title: String,
    val target: PdfTarget?,
    val children: List<PdfOutlineItem>,
)

internal fun PdfiumNative.readOutline(document: Long): List<PdfOutlineItem> =
    readOutlineItems(document, parent = 0L, depth = 0, seen = mutableSetOf())

/** A damaged file's entries may lead back to each other, so each of [seen] is read once and none past [MAX_DEPTH]. */
private fun PdfiumNative.readOutlineItems(
    document: Long,
    parent: Long,
    depth: Int,
    seen: MutableSet<Long>,
): List<PdfOutlineItem> {
    if (depth == MAX_DEPTH) return emptyList()
    return buildList {
        var bookmark = firstBookmark(document, parent)
        while (bookmark != 0L && seen.add(bookmark)) {
            add(
                PdfOutlineItem(
                    title = bookmarkTitle(bookmark).orEmpty(),
                    target = readTarget(document, bookmarkDestination(document, bookmark)),
                    children = readOutlineItems(document, bookmark, depth + 1, seen),
                ),
            )
            bookmark = nextBookmark(document, bookmark)
        }
    }
}

private const val MAX_DEPTH = 32
