package app.katari.entry.interactions.book.format.pdf.preparation

import app.katari.core.pdf.outline.PdfTarget
import app.katari.core.pdf.page.PdfLinkDestination
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.format.pdf.block.PdfPictureBlock
import app.katari.entry.interactions.book.format.pdf.block.PdfTextBlock
import app.katari.entry.interactions.book.format.pdf.chapter.PdfChapter
import app.katari.entry.interactions.book.format.pdf.chapter.PdfContentsEntry
import app.katari.entry.interactions.book.format.pdf.chapter.PdfPlaces
import app.katari.entry.interactions.book.format.pdf.page.PdfLine
import app.katari.entry.interactions.book.format.pdf.page.PdfPageItem

/** The names of the places the contents list and the links of a book lead to. */
internal class PdfAnchors(places: PdfPlaces, contents: List<PdfContentsEntry>, chapters: List<PdfChapter>) {
    private val names = mutableMapOf<PdfPageItem, MutableSet<String>>()
    private val linkedNames = mutableMapOf<PdfTarget, String>()
    private val chapterIds: Map<String, String>

    init {
        contents.flatMap(PdfContentsEntry::withDescendants).forEach { entry ->
            entry.start?.let { names.getOrPut(it, ::linkedSetOf) += entry.anchor }
        }
        places.pages.asSequence()
            .flatMap { it.lines }
            .flatMap(PdfLine::runs)
            .mapNotNull { (it.style.link as? PdfLinkDestination.InDocument)?.target }
            .distinct()
            .forEachIndexed { index, target ->
                places.itemAt(target)?.let { item ->
                    val name = "place-$index"
                    names.getOrPut(item, ::linkedSetOf) += name
                    linkedNames[target] = name
                }
            }
        chapterIds = buildMap {
            chapters.forEach { chapter ->
                chapter.blocks.forEach { block ->
                    val items = when (block) {
                        is PdfPictureBlock -> listOf(block.picture)
                        is PdfTextBlock -> block.lines
                    }
                    items.forEach { item -> names[item]?.forEach { put(it, chapter.id) } }
                }
            }
        }
    }

    fun of(item: PdfPageItem): Set<String> = names[item].orEmpty()

    /** What [toHref] made of a link's destination, as seen from the chapter [chapterId]. */
    fun resolve(href: String, chapterId: String): BookDocumentLinkTarget? {
        if (!href.startsWith('#')) {
            return href.takeIf { it.startsWith("https://", true) || it.startsWith("http://", true) }
                ?.let(BookDocumentLinkTarget::External)
        }
        val name = href.drop(1)
        return when (val target = chapterIds[name]) {
            null -> null
            chapterId -> BookDocumentLinkTarget.Anchor(name)
            else -> BookDocumentLinkTarget.Resource(target, name)
        }
    }

    fun toHref(destination: PdfLinkDestination): String? = when (destination) {
        is PdfLinkDestination.InDocument -> linkedNames[destination.target]?.let { "#$it" }
        is PdfLinkDestination.Web -> destination.address.trim()
    }
}
