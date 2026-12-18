package eu.kanade.tachiyomi.ui.reader.viewer.strip

import app.katari.entry.interactions.manga.reader.image.profile.DisplayProfile
import app.katari.entry.interactions.manga.reader.image.source.PageImage
import app.katari.entry.interactions.manga.reader.image.source.openPageImage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.viewer.page.PageRequest
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext

/**
 * Opens the image of [page], which the strip may not have composed, as [request] asks once its chapter's loader has
 * it, or returns null when it fails to load or can't be read. The caller closes the image.
 */
internal suspend fun openOffScreenPage(page: ReaderPage, request: PageRequest): PageImage? {
    if (!page.loadOffScreen()) return null
    val stream = page.stream ?: return null
    val bytes = withIOContext { stream().use { it.readBytes() } }
    return openPageImage(bytes, DisplayProfile.bytes, request.opening(page))
}

/**
 * Waits until the page's chapter's loader has its image, asking the loader for it alone, and returns whether it does;
 * false when it fails to load.
 */
internal suspend fun ReaderPage.loadOffScreen(): Boolean {
    if (status == Page.State.Ready) return true
    val loader = chapter.pageLoader ?: return false
    return coroutineScope {
        val loading = launchIO { loader.loadPage(this@loadOffScreen, 0) }
        val state = statusFlow.first { it == Page.State.Ready || it is Page.State.Error }
        loading.cancel()
        state == Page.State.Ready
    }
}
