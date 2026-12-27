package app.katari.entry.interactions.book.format.pdf.chapter

import app.katari.entry.interactions.book.format.pdf.block.PdfBlock
import app.katari.entry.interactions.book.format.pdf.block.PdfTextBlock
import app.katari.entry.interactions.book.format.pdf.page.PdfPageItem
import kotlin.math.roundToInt

internal class PdfChapter(val id: String, val title: String?, val blocks: List<PdfBlock>)

/**
 * Divides a book where its contents list does, as deep into the list as it takes to keep chapters short enough to read
 * and open quickly. Without a list, or where the list leaves a chapter too long, its headings divide it, and pages do
 * where there are no headings either.
 */
internal class PdfChapterSplitter(private val blocks: List<PdfBlock>) {
    private val positions = blocks.withIndex().associate { (position, block) -> block.firstItem to position }

    fun split(contents: List<PdfContentsEntry>): List<PdfChapter> {
        if (blocks.isEmpty()) return emptyList()
        val whole = Part(title = null, blocks.indices, contents)
        val chapters = if (contents.any { it.position() != null }) {
            whole.dividedAt(contents.starts())
        } else {
            whole.dividedAt(headings(whole.range))
        }
        val used = mutableMapOf<Int, Int>()
        return chapters.flatMap { it.shortened() }.map { part ->
            // Saved positions name the chapter, so its id may only change with the file.
            val page = blocks[part.range.first].firstItem.pageIndex + 1
            val count = used.merge(page, 1, Int::plus) ?: 1
            PdfChapter(
                id = if (count == 1) "page-$page" else "page-$page-$count",
                title = part.title,
                blocks = blocks.slice(part.range),
            )
        }
    }

    private fun Part.shortened(): List<Part> {
        if (range.sumOf { blocks[it].length } <= MAX_LENGTH) return listOf(this)
        val parts = dividedAt(children.starts()).takeIf { it.size > 1 }
            ?: dividedAt(headings(range.first + 1..range.last)).takeIf { it.size > 1 }
            ?: return dividedAtPages()
        return parts.flatMap { it.shortened() }
    }

    /** What comes before the first of [starts] stays with this part's title. */
    private fun Part.dividedAt(starts: List<Part>): List<Part> {
        val inside = starts.filter { it.range.first in range }
            .distinctBy { it.range.first }
            .sortedBy { it.range.first }
        val first = inside.firstOrNull() ?: return listOf(this)
        val before = Part(title, range.first..<first.range.first, emptyList()).takeUnless { it.range.isEmpty() }
        return listOfNotNull(before) + inside.mapIndexed { index, part ->
            val end = inside.getOrNull(index + 1)?.range?.first ?: (range.last + 1)
            Part(part.title, part.range.first..<end, part.children)
        }
    }

    private fun Part.dividedAtPages(): List<Part> {
        val starts = mutableListOf(range.first)
        var length = 0
        range.forEach { position ->
            val isPageStart = position > range.first &&
                blocks[position].firstItem.pageIndex != blocks[position - 1].firstItem.pageIndex
            if (isPageStart && length >= PAGES_LENGTH) {
                starts += position
                length = 0
            }
            length += blocks[position].length
        }
        return starts.mapIndexed { index, start ->
            val end = starts.getOrNull(index + 1) ?: (range.last + 1)
            Part(title.takeIf { index == 0 }, start..<end, emptyList())
        }
    }

    private fun List<PdfContentsEntry>.starts(): List<Part> = mapNotNull { entry ->
        entry.position()?.let { Part(entry.title, it..it, entry.children) }
    }

    /** An entry that leads nowhere itself starts where the first below it does. */
    private fun PdfContentsEntry.position(): Int? =
        start?.let(positions::get) ?: children.firstNotNullOfOrNull { it.position() }

    /** The largest headings that come back; a book's own title is larger still. */
    private fun headings(range: IntRange): List<Part> {
        val headings = range.filter { (blocks[it] as? PdfTextBlock)?.kind == PdfTextBlock.Kind.HEADING }
            .groupBy { ((blocks[it] as PdfTextBlock).size * 2).roundToInt() }
            .toSortedMap(reverseOrder())
            .values
            .firstOrNull { positions -> positions.distinctBy { blocks[it].firstItem.pageIndex }.size >= MIN_HEADINGS }
            .orEmpty()
        // "Chapter 1" and the chapter's name are often two headings, and a title page may have several more.
        val groups = mutableListOf<MutableList<Int>>()
        headings.forEach { position ->
            val group = groups.lastOrNull()
            val since = (group?.last() ?: (range.first - 1)) + 1..<position
            when {
                since.isEmpty() && group != null -> group += position
                since.isEmpty() || since.sumOf { blocks[it].length } >= MIN_LENGTH ->
                    groups += mutableListOf(position)
            }
        }
        return groups.map { group ->
            val title = group.joinToString(" ") { position ->
                (blocks[position] as PdfTextBlock).lines.joinToString(" ") { it.text }
            }
            Part(title, group.first()..group.first(), emptyList())
        }
    }

    private class Part(val title: String?, val range: IntRange, val children: List<PdfContentsEntry>)

    private companion object {
        /** In characters, about 60 pages. */
        const val MAX_LENGTH = 120_000

        /** About 20 pages. */
        const val PAGES_LENGTH = 40_000
        const val MIN_HEADINGS = 3

        /** What it takes for a heading to start another chapter. */
        const val MIN_LENGTH = 300
    }
}
