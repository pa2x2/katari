package app.katari.entry.interactions.manga.reader.image.render

import app.katari.core.image.draw.concurrentBitmapRenders
import app.katari.core.image.release
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * What [render] makes of every one of [items], in their order, as many at once as the platform renders. Frees all of it
 * if one fails or the caller is cancelled.
 */
internal suspend fun <T> renderEach(
    items: List<T>,
    render: suspend (T) -> List<RenderedRegion>,
): List<RenderedRegion> {
    val renders = Semaphore(concurrentBitmapRenders)
    // Kept beside the results, which a cancelled render loses even when it ran to its end
    val rendered = ConcurrentLinkedQueue<RenderedRegion>()
    try {
        return coroutineScope {
            items.map { item ->
                async(Dispatchers.Default) { renders.withPermit { render(item).also(rendered::addAll) } }
            }.awaitAll().flatten()
        }
    } catch (e: Throwable) {
        // The scope has waited for every render under way, so nothing is added after this
        rendered.forEach { it.pixels.release() }
        throw e
    }
}
