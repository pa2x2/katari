package app.katari.entry.interactions.book.document.reader.paging

import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerItem
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import tachiyomi.domain.entry.model.EntryChapter

/**
 * Calculates section pages off the UI thread and keeps unchanged neighbours when the window moves. A block that is
 * neither text nor among the measured rich heights takes a page of its own.
 */
internal class BookDocumentPagePreparation(private val textMeasurer: BookDocumentPageTextMeasurer) {
    private val sections = mutableMapOf<String, PreparedSection>()

    suspend fun prepare(
        items: List<BookDocumentViewerItem<EntryChapter>>,
        width: Int,
        height: Int,
        richHeights: Map<String, Int>,
    ): List<BookDocumentPage> = withContext(textMeasurer.dispatcher) {
        textMeasurer.retain(items, width)
        val groups = items.groupBy { it.paginationGroup() }
        sections.keys.retainAll(groups.keys)
        val context = currentCoroutineContext()
        groups.flatMap { (key, group) ->
            context.ensureActive()
            val groupHeights = group.mapNotNull { item -> richHeights[item.key]?.let { item.key to it } }.toMap()
            val cached = sections[key]
            if (cached != null && cached.items.size == group.size &&
                cached.items.indices.all { cached.items[it] === group[it] } && cached.richHeights == groupHeights
            ) {
                cached.pages
            } else {
                val pages = assembleBookDocumentPages(
                    group,
                    height,
                    takesOwnPage = { !it.isText && it.key !in richHeights },
                ) { fragment ->
                    context.ensureActive()
                    if ((fragment.item as? BookDocumentViewerItem.Block)?.isText == true) {
                        textMeasurer.measure(fragment)
                    } else {
                        richHeights.getValue(fragment.item.key) to emptyList()
                    }
                }
                sections[key] = PreparedSection(group, groupHeights, pages)
                pages
            }
        }
    }

    private val BookDocumentViewerItem.Block<*>.isText get() = content.content is BookDocumentBlockContent.Text

    private class PreparedSection(
        val items: List<BookDocumentViewerItem<EntryChapter>>,
        val richHeights: Map<String, Int>,
        val pages: List<BookDocumentPage>,
    )
}
