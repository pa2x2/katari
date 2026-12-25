package eu.kanade.tachiyomi.ui.entry.chapters

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.interactions.source.EntryWebViewHeadersResolution
import app.katari.entry.interactions.source.rememberSourcePageReturn
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/**
 * Opens a chapter's page at its source, given the chapter and the entry it belongs to, such as to unlock it there, and
 * calls [onReturned] once the person comes back, as [rememberSourcePageReturn] does. Null without a web view: a page
 * opened in a browser doesn't come back to the app.
 */
@Composable
fun rememberChapterSourcePage(onReturned: () -> Unit): ((owner: Entry, chapter: EntryChapter) -> Unit)? {
    val graph = LocalAppUiGraph.current
    val navigator = LocalNavigator.currentOrThrow
    val startVisit = rememberSourcePageReturn(onReturned)
    return remember(graph, navigator, startVisit) {
        val destination = graph.webViewDestination
        if (!destination.isAvailable) return@remember null
        val webViewFeature = graph.entryWebViewFeature
        val open = { owner: Entry, chapter: EntryChapter ->
            when (val page = webViewFeature.resolveChild(owner, chapter)) {
                is EntryChildWebViewResolution.Available -> {
                    val headers = webViewFeature.resolveHeaders(page.sourceId)
                    startVisit()
                    navigator.push(
                        destination.screen(
                            url = page.url,
                            title = chapter.name,
                            sourceId = page.sourceId,
                            headers = (headers as? EntryWebViewHeadersResolution.Available)?.headers.orEmpty(),
                        ),
                    )
                }
                is EntryChildWebViewResolution.Failed ->
                    navigator.logcat(LogPriority.ERROR, page.cause) { "Failed to get chapter URL" }
                is EntryChildWebViewResolution.Missing, is EntryChildWebViewResolution.Unsupported -> Unit
            }
        }
        open
    }
}
