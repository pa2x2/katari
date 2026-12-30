package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import org.jsoup.nodes.Element
import org.jsoup.nodes.Node

/** Ids of elements that drew nothing themselves, waiting for the next block, where links to them then lead. */
internal class HtmlProsePendingFragments(initial: List<String>) {
    private val ids = LinkedHashSet(initial)

    val waiting: List<String>
        get() = ids.toList()

    /** Waits with the ids of [node] and of everything in it. */
    fun add(node: Node) {
        (node as? Element)?.getAllElements()?.forEach { ids += it.fragments() }
    }

    /** Called once a block took the ids [waiting]. */
    fun taken() = ids.clear()

    /** Leads the ids nothing followed to the end of the last block added to [destination] since [start]. */
    fun leadToEndOf(destination: MutableList<HtmlProseParsedBlock>, start: Int) {
        if (ids.isEmpty() || destination.size == start) return
        val last = destination.last()
        destination[destination.lastIndex] = last.copy(
            fragments = (last.fragments + ids).distinct(),
            anchors = ids.associateWith { last.text.trimEnd().length } + last.anchors,
        )
        taken()
    }
}
