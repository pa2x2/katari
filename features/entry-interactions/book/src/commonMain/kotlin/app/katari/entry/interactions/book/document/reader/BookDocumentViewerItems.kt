package app.katari.entry.interactions.book.document.reader

import androidx.compose.runtime.Stable
import app.katari.entry.interactions.book.document.model.BookDocumentPosition
import app.katari.entry.interactions.book.document.model.BookDocumentPublicationProgress
import app.katari.entry.interactions.book.document.reader.box.BookDocumentBoxIndex
import app.katari.entry.interactions.book.document.reader.transition.toViewerItem
import app.katari.entry.interactions.book.document.render.PreparedBookDocument
import app.katari.entry.interactions.book.preparation.BookPublicationResourceLoader
import app.katari.entry.interactions.viewer.EntryChildTransition
import app.katari.entry.interactions.viewer.EntryChildWindow
import app.katari.entry.interactions.viewer.entryChildTransitionItemAtAnchor
import kotlin.math.roundToInt

@Stable
internal data class BookDocumentSection<T>(
    val key: String,
    val owner: T,
    val document: PreparedBookDocument,
    val initialPosition: BookDocumentPosition,
    val resourceLoader: BookPublicationResourceLoader?,
    val publicationProgress: BookDocumentPublicationProgress = BookDocumentPublicationProgress(
        listOf(document.document),
    ),
) {
    private val viewerBlockCache = mutableMapOf<Int, BookDocumentViewerItem.Block<T>>()
    private val viewerBlockKeyPrefix = "document:$key:${document.document.resourceId}:"

    /**
     * The surrounding viewer window changes while a section stays loaded. Keep each projected row
     * with the prepared section once requested, while leaving offscreen rows unallocated until the
     * lazy list or its prefetch strategy actually needs them.
     */
    val viewerBlocks: List<BookDocumentViewerItem.Block<T>> = object : AbstractList<BookDocumentViewerItem.Block<T>>() {
        override val size: Int
            get() = document.blocks.size

        override fun get(index: Int): BookDocumentViewerItem.Block<T> = viewerBlockCache.getOrPut(index) {
            BookDocumentViewerItem.Block(this@BookDocumentSection, document.blocks[index])
        }
    }

    private val viewerBlockIndices by lazy(LazyThreadSafetyMode.NONE) {
        buildMap(document.blocks.size) {
            document.blocks.forEachIndexed { index, block -> put(block.id.value, index) }
        }
    }

    val boxIndex: BookDocumentBoxIndex by lazy(LazyThreadSafetyMode.NONE) {
        BookDocumentBoxIndex(document.document.content)
    }

    val hasReadings: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) {
        document.blocks.any { block -> block.inlineStyles.any { it.style.reading != null } }
    }

    val hasEmphasisMarks: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) {
        document.blocks.any { block -> block.inlineStyles.any { it.style.emphasisMark != null } }
    }

    fun viewerBlockIndex(blockId: app.katari.entry.interactions.book.document.model.BookDocumentBlockId): Int =
        viewerBlockIndices[blockId.value] ?: -1

    fun viewerBlockIndex(key: Any): Int {
        val stableKey = key as? String ?: return -1
        if (!stableKey.startsWith(viewerBlockKeyPrefix)) return -1
        return viewerBlockIndices[stableKey.removePrefix(viewerBlockKeyPrefix)] ?: -1
    }

    fun viewerBlockKey(blockId: app.katari.entry.interactions.book.document.model.BookDocumentBlockId): String =
        viewerBlockKeyPrefix + blockId.value

    fun totalProgression(progression: Float): Float = publicationProgress
        .totalProgression(document.document.resourceId, progression.toDouble())
        .toFloat()

    init {
        require(key.isNotBlank()) { "document section key must not be blank" }
        require(document.document.contains(initialPosition)) { "initial position must belong to the section document" }
    }
}

@Stable
internal data class BookDocumentPublicationSections<T>(
    val sections: List<BookDocumentSection<T>>,
    val initialSectionKey: String,
) {
    val initialSection: BookDocumentSection<T>
        get() = sections.first { it.key == initialSectionKey }

    init {
        require(sections.isNotEmpty()) { "document publication sections must not be empty" }
        require(sections.map { it.key }.distinct().size == sections.size) {
            "document publication section keys must be unique"
        }
        require(sections.any { it.key == initialSectionKey }) {
            "initial section must belong to the document publication"
        }
    }
}

@Stable
internal sealed interface BookDocumentViewerItem<T> {
    val key: String

    data class Block<T>(
        val section: BookDocumentSection<T>,
        val content: app.katari.entry.interactions.book.document.model.BookDocumentBlock,
    ) : BookDocumentViewerItem<T> {
        override val key = section.viewerBlockKey(content.id)
    }

    data class Transition<T>(
        val transition: EntryChildTransition<T>,
        override val key: String,
    ) : BookDocumentViewerItem<T>
}

internal fun <T, K> buildBookDocumentViewerItems(
    window: EntryChildWindow<T>,
    loaded: Map<K, BookDocumentSection<T>>,
    keyOf: (T) -> K,
): BookDocumentViewerDataset<T> = buildBookDocumentPublicationViewerItems(
    window = window,
    loaded = loaded.mapValues { (_, section) -> BookDocumentPublicationSections(listOf(section), section.key) },
    keyOf = keyOf,
)

internal fun <T, K> buildBookDocumentPublicationViewerItems(
    window: EntryChildWindow<T>,
    loaded: Map<K, BookDocumentPublicationSections<T>>,
    keyOf: (T) -> K,
): BookDocumentViewerDataset<T> = BookDocumentViewerDataset(
    previous = window.previous?.let { previous -> loaded[keyOf(previous)]?.sections }.orEmpty(),
    previousTransition = window.previousTransition().toViewerItem(keyOf),
    current = requireNotNull(loaded[keyOf(window.current)]?.sections) {
        "The current document section must be loaded"
    },
    nextTransition = window.nextTransition().toViewerItem(keyOf),
    next = window.next?.let { next -> loaded[keyOf(next)]?.sections }.orEmpty(),
)

/**
 * A virtual list over the retained BOOK window. Chapter changes only shift three section
 * references, so they must not allocate or compare a row for every paragraph in those sections.
 */
@Stable
internal class BookDocumentViewerDataset<T>(
    val previous: List<BookDocumentSection<T>>,
    val previousTransition: BookDocumentViewerItem.Transition<T>,
    val current: List<BookDocumentSection<T>>,
    val nextTransition: BookDocumentViewerItem.Transition<T>,
    val next: List<BookDocumentSection<T>>,
) : AbstractList<BookDocumentViewerItem<T>>() {
    val identity = BookDocumentViewerDatasetIdentity(
        previous = previous.map(System::identityHashCode),
        current = current.map(System::identityHashCode),
        next = next.map(System::identityHashCode),
        previousBoundary = previousTransition.transition,
        nextBoundary = nextTransition.transition,
    )

    override val size = sectionItemCount(previous) + 1 + sectionItemCount(current) + 1 + sectionItemCount(next)

    override fun get(index: Int): BookDocumentViewerItem<T> {
        if (index !in indices) throw IndexOutOfBoundsException("Index: $index, size: $size")
        var offset = 0
        previous.forEach { section ->
            if (index < offset + section.viewerBlocks.size) return section.viewerBlocks[index - offset]
            offset += section.viewerBlocks.size
        }
        if (index == offset) return previousTransition
        offset += 1
        current.forEach { section ->
            if (index < offset + section.viewerBlocks.size) return section.viewerBlocks[index - offset]
            offset += section.viewerBlocks.size
        }
        if (index == offset) return nextTransition
        offset += 1
        next.forEach { section ->
            if (index < offset + section.viewerBlocks.size) return section.viewerBlocks[index - offset]
            offset += section.viewerBlocks.size
        }
        throw IndexOutOfBoundsException("Index: $index, size: $size")
    }

    fun indexOfSection(sectionKey: String): Int = sectionOffset(sectionKey)

    fun indexOfPosition(sectionKey: String, position: BookDocumentPosition): Int {
        val section = sections().firstOrNull { it.key == sectionKey } ?: return -1
        val blockIndex = section.viewerBlockIndex(position.blockId)
        return if (blockIndex < 0) -1 else sectionOffset(sectionKey) + blockIndex
    }

    fun indexOfKey(key: Any): Int {
        for (section in sections()) {
            val blockIndex = section.viewerBlockIndex(key)
            if (blockIndex >= 0) return sectionOffset(section.key) + blockIndex
        }
        return when (key) {
            previousTransition.key -> sectionItemCount(previous)
            nextTransition.key -> sectionItemCount(previous) + 1 + sectionItemCount(current)
            else -> -1
        }
    }

    fun transitionKeysChangingDirection(other: BookDocumentViewerDataset<T>): Set<String> {
        val otherDirections = listOf(other.previousTransition, other.nextTransition)
            .associate { transition -> transition.key to transition.transition.direction }
        return buildSet(2) {
            listOf(previousTransition, nextTransition).forEach { transition ->
                val otherDirection = otherDirections[transition.key] ?: return@forEach
                if (transition.transition.direction != otherDirection) add(transition.key)
            }
        }
    }

    /**
     * A newly prepared next section only extends the dataset tail. Every existing item keeps its
     * index and stable key, so the lazy list can consume this update without interrupting a scroll.
     */
    fun isStablePrefixOf(other: BookDocumentViewerDataset<T>): Boolean =
        next.isEmpty() &&
            other.next.isNotEmpty() &&
            identity.previous == other.identity.previous &&
            identity.current == other.identity.current &&
            identity.previousBoundary == other.identity.previousBoundary &&
            identity.nextBoundary == other.identity.nextBoundary

    /**
     * Advancing into the already appended next section only removes content before that section
     * and adds its new forward boundary. Once the shared boundary is offscreen, every visible
     * block keeps its stable key and order, so the lazy list can adopt the new window mid-scroll.
     */
    fun advancesToLoadedNext(other: BookDocumentViewerDataset<T>): Boolean =
        next.isNotEmpty() &&
            other.identity.previous == identity.current &&
            other.identity.current == identity.next &&
            identity.nextBoundary == other.identity.previousBoundary

    /**
     * Moving back into the already prepended previous section only removes content after that
     * section and adds its new backward boundary. Once the shared boundary is offscreen, every
     * visible block keeps its stable key and order, so the lazy list can adopt the new window
     * mid-scroll.
     */
    fun retreatsToLoadedPrevious(other: BookDocumentViewerDataset<T>): Boolean =
        previous.isNotEmpty() &&
            other.identity.current == identity.previous &&
            other.identity.next == identity.current &&
            identity.previousBoundary == other.identity.nextBoundary

    private fun sectionOffset(sectionKey: String): Int {
        var offset = 0
        previous.forEach { section ->
            if (section.key == sectionKey) return offset
            offset += section.viewerBlocks.size
        }
        offset += 1
        current.forEach { section ->
            if (section.key == sectionKey) return offset
            offset += section.viewerBlocks.size
        }
        offset += 1
        next.forEach { section ->
            if (section.key == sectionKey) return offset
            offset += section.viewerBlocks.size
        }
        return -1
    }

    private fun sections(): List<BookDocumentSection<T>> = previous + current + next

    private fun sectionItemCount(sections: List<BookDocumentSection<T>>) = sections.sumOf { it.viewerBlocks.size }
}

/**
 * The reading-position identity of a dataset window. Section identity is what scroll restoration
 * anchors to; chapter boundaries are compared through the [EntryChildTransition] identity
 * contract (populated edges are direction-free, terminals stay direction-sensitive), never
 * through the rendered transition row's key.
 */
internal data class BookDocumentViewerDatasetIdentity<T>(
    val previous: List<Int>,
    val current: List<Int>,
    val next: List<Int>,
    val previousBoundary: EntryChildTransition<T>,
    val nextBoundary: EntryChildTransition<T>,
)

internal data class BookDocumentVisibleItemLayout(
    val index: Int,
    val key: Any,
    val offset: Int,
    val size: Int,
)

internal data class BookDocumentViewerDatasetAnchor(
    val index: Int,
    val scrollOffset: Int,
)

internal fun <T> bookDocumentViewerDatasetAnchor(
    items: BookDocumentViewerDataset<T>,
    visibleItems: List<BookDocumentVisibleItemLayout>,
    viewportStartOffset: Int,
): BookDocumentViewerDatasetAnchor? {
    visibleItems.forEach { layout ->
        val index = items.indexOfKey(layout.key)
        if (index >= 0) {
            return BookDocumentViewerDatasetAnchor(
                index = index,
                scrollOffset = viewportStartOffset - layout.offset,
            )
        }
    }
    return null
}

internal fun <T> bookDocumentViewerLocation(
    items: List<BookDocumentViewerItem<T>>,
    visibleItems: List<BookDocumentVisibleItemLayout>,
    viewportStartOffset: Int,
    viewportEndOffset: Int,
): BookDocumentViewerLocation<T>? {
    val topLayout = visibleItems.firstOrNull { it.offset == viewportStartOffset }
    val topItem = topLayout?.let { layout ->
        (
            items.getOrNull(layout.index)?.takeIf { it.key == layout.key }
                ?: items.firstOrNull { it.key == layout.key }
            ) as? BookDocumentViewerItem.Block
    }
    if (
        topItem != null &&
        topItem.content.id == topItem.section.document.document.blocks.firstOrNull()?.id
    ) {
        val position = BookDocumentPosition(topItem.content.id, 0)
        val progression = topItem.section.document.document.progressionAt(position)
        return BookDocumentViewerLocation(
            section = topItem.section,
            position = position,
            progression = progression,
            visualProgression = bookDocumentVisualProgress(
                section = topItem.section,
                items = items,
                visibleItems = visibleItems,
                viewportStartOffset = viewportStartOffset,
                viewportEndOffset = viewportEndOffset,
            ) ?: progression,
        )
    }
    // The reading position is the passage at the top of the viewport, where every restore puts it back: opening the
    // book, another device's place, a link, and a page in paged mode, which starts with it. Under a chapter's
    // separator, it is the start of the text below.
    val viewportAnchor = viewportStartOffset
    // A chapter-window update can expose layout indexes from the previous item set for one frame.
    // Keep the index as the normal fast path, but use the stable key when that index has moved.
    val (layout, item) = visibleItems
        .filter { it.offset + it.size > viewportAnchor }
        .sortedBy { it.offset }
        .firstNotNullOfOrNull { layout ->
            (layout.resolveViewerItem(items) as? BookDocumentViewerItem.Block)?.let { layout to it }
        }
        ?: return null
    val fraction = (viewportAnchor - layout.offset).toFloat()
        .div(layout.size.coerceAtLeast(1))
        .coerceIn(0f, 1f)
    val position = BookDocumentPosition(
        blockId = item.content.id,
        offsetWithinBlock = (item.content.logicalLength * fraction).roundToInt(),
    )
    val progression = item.section.document.document.progressionAt(position)
    return BookDocumentViewerLocation(
        section = item.section,
        position = position,
        progression = progression,
        visualProgression = bookDocumentVisualProgress(
            section = item.section,
            items = items,
            visibleItems = visibleItems,
            viewportStartOffset = viewportStartOffset,
            viewportEndOffset = viewportEndOffset,
        ) ?: progression,
    )
}

internal fun <T> bookDocumentViewerTransitionAtAnchor(
    items: List<BookDocumentViewerItem<T>>,
    visibleItems: List<BookDocumentVisibleItemLayout>,
    viewportStartOffset: Int,
    viewportEndOffset: Int,
    canScrollBackward: Boolean = true,
    canScrollForward: Boolean = true,
): EntryChildTransition<T>? {
    val viewportAnchor = (viewportStartOffset + viewportEndOffset) / 2
    val centeredLayout = visibleItems.firstOrNull {
        viewportAnchor >= it.offset && viewportAnchor < it.offset + it.size
    }
    val centeredItem = centeredLayout?.resolveViewerItem(items)
    val firstVisibleItem = visibleItems.firstOrNull()?.resolveViewerItem(items)
    val lastVisibleItem = visibleItems.lastOrNull()?.resolveViewerItem(items)
    return entryChildTransitionItemAtAnchor(
        centeredItem = centeredItem,
        firstVisibleItem = firstVisibleItem,
        lastVisibleItem = lastVisibleItem,
        canScrollBackward = canScrollBackward,
        canScrollForward = canScrollForward,
        transitionOf = { (it as? BookDocumentViewerItem.Transition)?.transition },
        isActionable = { _, transition ->
            transition.to == null || items.none { item ->
                item is BookDocumentViewerItem.Block && item.section.owner == transition.to
            }
        },
    )
        ?.let { it as? BookDocumentViewerItem.Transition }
        ?.transition
}

internal fun <T> BookDocumentVisibleItemLayout.resolveViewerItem(
    items: List<BookDocumentViewerItem<T>>,
): BookDocumentViewerItem<T>? =
    items.getOrNull(index)?.takeIf { it.key == key }
        ?: items.firstOrNull { it.key == key }

internal fun <T> List<BookDocumentViewerItem<T>>.indexOfPosition(
    sectionKey: String,
    position: BookDocumentPosition,
): Int = indexOfFirst { item ->
    item is BookDocumentViewerItem.Block &&
        item.section.key == sectionKey &&
        item.content.id == position.blockId
}

/** The scroll offset that puts [offsetWithinBlock] of a block [itemSize] tall at the top of the viewport. */
internal fun blockScrollOffset(
    itemSize: Int,
    blockLength: Int,
    offsetWithinBlock: Int,
    viewportStartOffset: Int,
): Int {
    if (itemSize <= 0 || blockLength <= 0) return 0
    val offsetWithinItem =
        (itemSize * offsetWithinBlock.coerceIn(0, blockLength).toFloat() / blockLength).roundToInt()
    return offsetWithinItem - viewportStartOffset
}

internal fun bookDocumentScrollOffset(
    document: PreparedBookDocument,
    position: BookDocumentPosition,
    itemSize: Int,
    viewportStartOffset: Int,
): Int {
    if (document.document.logicalOffset(position) == 0) return 0
    val block = document.block(position.blockId) ?: return 0
    return blockScrollOffset(
        itemSize = itemSize,
        blockLength = block.logicalLength,
        offsetWithinBlock = position.offsetWithinBlock,
        viewportStartOffset = viewportStartOffset,
    )
}
