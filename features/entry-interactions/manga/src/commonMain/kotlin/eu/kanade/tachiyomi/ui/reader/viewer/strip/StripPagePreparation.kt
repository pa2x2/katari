package eu.kanade.tachiyomi.ui.reader.viewer.strip

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import app.katari.entry.interactions.manga.reader.image.filter.LocalPageFilters
import app.katari.entry.interactions.manga.reader.image.filter.PageFilters
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.displayedSize
import app.katari.entry.interactions.manga.reader.image.render.BYTES_PER_PIXEL
import app.katari.entry.interactions.manga.reader.image.render.RenderedPage
import app.katari.entry.interactions.manga.reader.image.render.decodeAtWidth
import app.katari.entry.interactions.manga.reader.image.source.PageImage
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderViewerItem
import eu.kanade.tachiyomi.ui.reader.viewer.key
import eu.kanade.tachiyomi.ui.reader.viewer.page.PageContent
import eu.kanade.tachiyomi.ui.reader.viewer.page.PageRequest
import eu.kanade.tachiyomi.ui.reader.viewer.page.openShown
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.distinctUntilChanged
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * Opens and decodes the pages the long strip is about to reach while the reader is still on the ones before, so they
 * show at once when they scroll in. The strip composes only the pages a short distance off screen, and a tall page,
 * many screens long, takes about half a second to decode on a mid-range phone, longer than a fling takes to cover that
 * distance; so the pages prepared here reach [AHEAD_SCREENS] screens past those on screen in the direction the reader
 * moves, whatever their size, as long as their pixels stay within [AHEAD_BYTES]. A page's size is known only once it
 * opens, so the pages past one not opened yet wait until it is.
 *
 * A page composed later takes the image opened here ([takeOpened]) and its strips ([take]), waiting for them if they
 * are still being opened or decoded, instead of doing either a second time; a page composed first is [claim]ed, so it
 * isn't prepared here as well. What no page took is freed once its page is neither on screen nor ahead. Used on the
 * main thread only.
 */
internal class StripPagePreparation {
    private val prepared = mutableMapOf<ReaderPage, PreparedPage>()
    private val claimed = mutableSetOf<ReaderPage>()

    /** How many pages were opened here, which tells what is ahead again now that their sizes are known. */
    var openedPages by mutableIntStateOf(0)
        private set

    /**
     * Starts preparing each of [ahead] in [scope], opening it with [open] and decoding its strips with [render], and
     * frees what was prepared for pages not [kept].
     */
    fun update(
        scope: CoroutineScope,
        ahead: List<ReaderPage>,
        kept: Set<ReaderPage>,
        open: suspend (ReaderPage) -> PageContent.Shown?,
        render: suspend (ReaderPage, PageContent.Shown) -> PreparedStrips?,
    ) {
        prepared.keys.filter { it !in kept }.forEach { prepared.remove(it)?.discard() }
        for (page in ahead) {
            if (page !in prepared && page !in claimed) {
                prepared[page] = PreparedPage(scope, page, { open(it)?.also { openedPages++ } }, render)
            }
        }
    }

    /** Marks [page] as composed, which opens and decodes it itself unless it takes what was prepared here. */
    fun claim(page: ReaderPage) {
        claimed += page
    }

    fun unclaim(page: ReaderPage) {
        claimed -= page
    }

    /**
     * The image of [page] opened here as [request] asks, which the caller then owns and closes, or null when there is
     * none and the caller opens the page itself.
     */
    suspend fun takeOpened(page: ReaderPage, request: PageRequest): PageContent.Shown? {
        val preparing = prepared[page] ?: return null
        val content = preparing.handOver() ?: return null
        if (content.cropBorders == request.cropBorders && content.layout == request.layout(page, content.image.size)) {
            return content
        }
        content.image.close()
        return null
    }

    /**
     * The strips prepared for [page] if they were decoded as it shows, opened with [cropBorders] in [layout], [width]
     * screen pixels wide through [filters], or null when there are none and the caller decodes them itself.
     */
    suspend fun take(
        page: ReaderPage,
        cropBorders: Boolean,
        layout: PageImageLayout,
        width: Int,
        filters: PageFilters,
    ): RenderedPage? {
        val preparing = prepared.remove(page) ?: return null
        val strips = try {
            preparing.strips.await()
        } catch (e: CancellationException) {
            // Either the caller left, which frees what is being decoded, or the preparation stopped and the caller
            // decodes the page itself
            preparing.discard()
            currentCoroutineContext().ensureActive()
            return null
        }
        preparing.closeUntaken()
        if (strips == null) return null
        if (strips.request == PreparedRequest(cropBorders, layout, width, filters)) return strips.page
        strips.page.release()
        return null
    }

    /** Frees everything prepared, as when the settings that open pages change or the strip leaves. */
    fun clear() {
        prepared.values.forEach { it.discard() }
        prepared.clear()
    }
}

/**
 * A page being opened with [open], then decoded with [render], in [scope]. Its image is the preparation's to close
 * until it is handed over to the page composed for it.
 */
private class PreparedPage(
    scope: CoroutineScope,
    page: ReaderPage,
    open: suspend (ReaderPage) -> PageContent.Shown?,
    render: suspend (ReaderPage, PageContent.Shown) -> PreparedStrips?,
) {
    private val opened = scope.async { open(page) }
    val strips = scope.async { opened.await()?.let { render(page, it) } }
    private var handedOver = false
    private var discarded = false

    /** The opened page, which the caller owns from now on; null when it couldn't be opened or was handed over. */
    suspend fun handOver(): PageContent.Shown? {
        if (handedOver) return null
        val content = try {
            opened.await()
        } catch (e: CancellationException) {
            // The preparation stopped, so the caller opens the page itself, unless it left
            currentCoroutineContext().ensureActive()
            return null
        }
        if (content == null || discarded) return null
        handedOver = true
        return content
    }

    /** Closes the image opened here unless the page composed for it took it. */
    fun closeUntaken() {
        if (!handedOver) opened.discard { it.image.close() }
    }

    /** Frees the strips and closes the image, unless it was handed over, whether done yet or not. */
    fun discard() {
        discarded = true
        strips.discard { it.page.release() }
        closeUntaken()
    }
}

/** [page] rendered as [request] asked. */
internal class PreparedStrips(val request: PreparedRequest, val page: RenderedPage)

/** A page opened with [cropBorders] in [layout], [width] screen pixels wide through [filters]. */
internal data class PreparedRequest(
    val cropBorders: Boolean,
    val layout: PageImageLayout,
    val width: Int,
    val filters: PageFilters,
)

// What is still being made is freed once made, since a native decode or open runs to its end
private fun <T : Any> Deferred<T?>.discard(free: (T) -> Unit) {
    cancel()
    invokeOnCompletion { cause -> if (cause == null) getCompleted()?.let(free) }
}

/**
 * Keeps [StripViewer.preparation] preparing the pages ahead of those on screen, for pages [width] screen pixels wide
 * through the [LocalPageFilters], starting over when the settings that open pages change.
 */
@Composable
internal fun StripViewer.PrepareUpcomingPages(width: Int) {
    val settingsKey = imageSettingsKey()
    val filters = LocalPageFilters.current
    DisposableEffect(settingsKey, width, filters) { onDispose { preparation.clear() } }
    LaunchedEffect(settingsKey, width, filters) {
        if (width <= 0) return@LaunchedEffect
        val scope = this
        val direction = StripDirection()
        snapshotFlow { shownSlots() to preparation.openedPages }.distinctUntilChanged().collect { (shown) ->
            if (shown == null) return@collect
            val backward = direction.follow(shown)
            val upcoming = upcomingPages(shown, backward, width, settingsKey)
            preparation.update(
                scope = scope,
                ahead = upcoming.ahead,
                kept = upcoming.kept,
                open = { page ->
                    openPrepared(page)?.also {
                        pageSizes[ReaderViewerItem.Page(page).key, settingsKey] = it.layout.displayedSize(it.image.size)
                    }
                },
                render = { page, content -> renderPrepared(page, content, width, filters) },
            )
        }
    }
}

/** The slots [first] to [last] of [items] on screen. */
private data class ShownSlots(val items: List<ReaderViewerItem>, val first: Int, val last: Int)

// Null while the list hasn't laid out the slots it has now
private fun StripViewer.shownSlots(): ShownSlots? {
    val visible = listState.layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) return null
    val slots = items
    if (visible.any { slots.getOrNull(it.index)?.key != it.key }) return null
    return ShownSlots(slots, visible.first().index, visible.last().index)
}

/**
 * Which way the reader moves through the strip, told by the slots on screen rather than by the last scroll: the strip
 * also scrolls itself, as when it keeps a page growing upward in place, which would read as the reader turning back.
 * Slots are followed by key, so slots put in front, as a previous chapter's pages, don't read as a move. A jump, which
 * leaves none of the slots on screen, tells no direction: the reader goes on toward the end from where it lands.
 */
private class StripDirection {
    private var firstKey: Any? = null
    private var lastKey: Any? = null
    private var backward = false

    /** Follows the slots now on screen and returns whether the reader moves toward the start. */
    fun follow(shown: ShownSlots): Boolean {
        val previousFirst = shown.items.indexOfFirst { it.key == firstKey }
        val previousLast = shown.items.indexOfFirst { it.key == lastKey }
        if (previousFirst != -1 && previousLast != -1) {
            val jumped = shown.last < previousFirst || shown.first > previousLast
            if (jumped) {
                backward = false
            } else if (shown.first < previousFirst || shown.last < previousLast) {
                backward = true
            } else if (shown.first > previousFirst || shown.last > previousLast) {
                backward = false
            }
        }
        firstKey = shown.items[shown.first].key
        lastKey = shown.items[shown.last].key
        return backward
    }
}

/** The pages to prepare ahead, nearest first, and those whose preparation is kept: the ones on screen and ahead. */
private data class UpcomingPages(val ahead: List<ReaderPage>, val kept: Set<ReaderPage>)

/**
 * The pages past [shown] toward the start when [backward], else toward the end, [width] screen pixels wide: at least
 * one, then as many as reach [AHEAD_SCREENS] screens while their pixels stay within [AHEAD_BYTES]. A page's size is
 * known under [settingsKey] once it opened; the pages stop at the first one not opened yet, which may be a page many
 * screens tall, and go on once it opens.
 */
private fun StripViewer.upcomingPages(
    shown: ShownSlots,
    backward: Boolean,
    width: Int,
    settingsKey: Any,
): UpcomingPages {
    val screen = listState.layoutInfo.viewportSize.height.toLong()
    val step = if (backward) -1 else 1
    val ahead = mutableListOf<ReaderPage>()
    var covered = 0L
    var bytes = 0L
    var index = if (backward) shown.first - 1 else shown.last + 1
    while (index in shown.items.indices && (ahead.isEmpty() || covered < AHEAD_SCREENS * screen)) {
        val item = shown.items[index]
        index += step
        if (item !is ReaderViewerItem.Page) continue
        val size = pageSizes[item.key, settingsKey]
        if (size == null) {
            ahead += item.page
            break
        }
        val height = width.toLong() * size.height / size.width
        val pageBytes = width * height * BYTES_PER_PIXEL
        if (ahead.isNotEmpty() && bytes + pageBytes > AHEAD_BYTES) break
        ahead += item.page
        covered += height
        bytes += pageBytes
    }
    val onScreen = (shown.first..shown.last).mapNotNull { (shown.items[it] as? ReaderViewerItem.Page)?.page }
    return UpcomingPages(ahead, ahead.toSet() + onScreen)
}

/** Opens [page] as the strip opens the pages it composes once its chapter's loader has it, or null when it can't. */
private suspend fun StripViewer.openPrepared(page: ReaderPage): PageContent.Shown? {
    if (!page.loadOffScreen()) return null
    return openShown(page, pageRequest()) as? PageContent.Shown
}

/** Decodes the strips of [page], opened as [content], [width] screen pixels wide through [filters]. */
private suspend fun StripViewer.renderPrepared(
    page: ReaderPage,
    content: PageContent.Shown,
    width: Int,
    filters: PageFilters,
): PreparedStrips? {
    val image = content.image as? PageImage.Still ?: return null
    return try {
        image.decodeAtWidth(content.layout, width, filters, decodeUrgency = { decodeUrgency(page) })?.let {
            PreparedStrips(PreparedRequest(content.cropBorders, content.layout, width, filters), it)
        }
    } catch (e: Throwable) {
        if (e is CancellationException) throw e
        page.logcat(LogPriority.ERROR, e) { "Page ${page.number} could not be prepared" }
        null
    }
}

// A few screens give a page's decode time to finish while a fling covers them
private const val AHEAD_SCREENS = 3

// About the pixels of the largest page decoded whole, so a strip of very tall pages prepares only the next one
private const val AHEAD_BYTES = 128L * 1024 * 1024
