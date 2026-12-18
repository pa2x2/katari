package eu.kanade.tachiyomi.ui.reader.viewer.page

import androidx.compose.ui.unit.IntSize
import app.katari.entry.interactions.manga.reader.image.background.PageBackground
import app.katari.entry.interactions.manga.reader.image.background.PageEdges
import app.katari.entry.interactions.manga.reader.image.background.chooseBackground
import app.katari.entry.interactions.manga.reader.image.background.edges
import app.katari.entry.interactions.manga.reader.image.enhancement.PageEnhancer
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.profile.DisplayProfile
import app.katari.entry.interactions.manga.reader.image.render.decodeForFirstRender
import app.katari.entry.interactions.manga.reader.image.source.PageImage
import app.katari.entry.interactions.manga.reader.image.source.PageOpening
import app.katari.entry.interactions.manga.reader.image.source.openPageImage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.supervisorScope
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat

/** What a viewer shows for a page while it loads, once it is ready, or when it failed. */
internal sealed interface PageContent {
    /** [progress] of the download from 0 to 1, or null before it starts. */
    data class Loading(val progress: Float?) : PageContent

    /**
     * [background] is what surrounds the page when the background follows the page, else null; [edges] are the colours
     * along its sides when the viewer asked for them, else null; [cropBorders] is whether [image] was opened without
     * its borders; [enhancer] enhances a still [image] once a viewer lays it out, null while enhancement is off.
     */
    data class Shown(
        val image: PageImage,
        val layout: PageImageLayout,
        val background: PageBackground?,
        val edges: PageEdges?,
        val cropBorders: Boolean,
        val enhancer: PageEnhancer?,
    ) : PageContent

    data class Failed(val error: Throwable?) : PageContent
}

/** What opening a page needs from its viewer, read when the page's image is ready. */
internal class PageRequest(
    val cropBorders: Boolean,
    val automaticBackground: Boolean,
    /** Whether the background shows beside the page rather than above and below it. */
    val backgroundBesidePage: Boolean,
    /** Whether opening reads the colours along the page's sides, which tell whether it turns whole as a leaf. */
    val readsEdges: Boolean,
    /** Decides the page's layout from its image size, and tells the viewer what that means for the pages around it. */
    val layout: (ReaderPage, imageSize: IntSize) -> PageImageLayout,
    /**
     * Screen pixels per image pixel the page shows at before it is zoomed, for an image of the size given, without
     * telling the viewer anything; null while the viewer isn't laid out.
     */
    val fittedScale: (ReaderPage, imageSize: IntSize) -> Float?,
    /** Ranks the page's decodes against other pages', lowest first. */
    val decodeUrgency: (ReaderPage) -> Int,
    /** What enhances a page once shown; null while enhancement is off. */
    val enhancer: (ReaderPage) -> PageEnhancer?,
) {
    /**
     * What opening [page] reads from its pixels, decoded once at the resolution its first render needs; null when
     * nothing does.
     */
    fun opening(page: ReaderPage): PageOpening? {
        if (!cropBorders && !automaticBackground && !readsEdges) return null
        return PageOpening(cropBorders) { decoder ->
            val fileSize = IntSize(decoder.width, decoder.height)
            decodeForFirstRender(decoder, fittedScale(page, fileSize)) { decodeUrgency(page) }
        }
    }
}

/**
 * Loads [page] through its chapter's loader and reports what to show through [onContent] until cancelled. The
 * opened image is handed over with [PageContent.Shown]; the receiver closes it once it no longer shows it.
 * [request] is read again each time the page becomes ready, so a retry follows settings changed since, and [open]
 * opens the page for it then. The loader also loads [preloadCount] pages after it, or as many as it chooses when that
 * is null.
 */
internal suspend fun loadReaderPage(
    page: ReaderPage,
    request: () -> PageRequest,
    onContent: (PageContent) -> Unit,
    open: suspend (ReaderPage, PageRequest) -> PageContent,
    preloadCount: Int? = null,
) {
    val loader = page.chapter.pageLoader ?: return
    supervisorScope {
        launchIO { if (preloadCount == null) loader.loadPage(page) else loader.loadPage(page, preloadCount) }
        page.statusFlow.collectLatest { state ->
            when (state) {
                Page.State.Queue, Page.State.LoadPage -> onContent(PageContent.Loading(null))
                Page.State.DownloadImage -> page.progressFlow.collectLatest {
                    onContent(PageContent.Loading(it / 100f))
                }
                Page.State.Ready -> onContent(open(page, request()))
                is Page.State.Error -> onContent(PageContent.Failed(state.error))
            }
        }
    }
}

/** Opens the image of [page], whose loader has it ready, as [request] asks, or tells why it can't. */
internal suspend fun openShown(page: ReaderPage, request: PageRequest): PageContent {
    val stream = page.stream ?: return PageContent.Failed(null)
    var image: PageImage? = null
    return try {
        val bytes = withIOContext { stream().use { it.readBytes() } }
        image = openPageImage(bytes, DisplayProfile.bytes, request.opening(page))
            ?: return PageContent.Failed(null)
        val layout = request.layout(page, image.size)
        val background = if (request.automaticBackground && image is PageImage.Still) {
            image.chooseBackground(layout, request.backgroundBesidePage)
        } else {
            null
        }
        val edges = if (request.readsEdges && image is PageImage.Still) image.edges(layout) else null
        PageContent.Shown(
            image,
            layout,
            background,
            edges,
            request.cropBorders,
            request.enhancer(page).takeIf {
                image is PageImage.Still
            },
        )
    } catch (e: Throwable) {
        image?.close()
        if (e is CancellationException) throw e
        page.logcat(LogPriority.ERROR, e) { "Page ${page.number} could not be opened" }
        PageContent.Failed(e)
    }
}
