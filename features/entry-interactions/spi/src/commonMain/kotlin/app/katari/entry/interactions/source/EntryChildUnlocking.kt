package app.katari.entry.interactions.source

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.core.metro.AppCoroutineScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.model.EntryChapter

/**
 * The way from a reader's end page to unlocking the next chapter at its source: the chapter's page there, and once the
 * person comes back from it, its entry's chapters read again from the source, so a chapter they unlocked opens the next
 * time it's read. The reader stays as it is meanwhile, since its reading order holds still while it's open.
 */
@Inject
@SingleIn(AppScope::class)
class EntryChildUnlocking(
    private val getEntry: GetEntry,
    private val webViewFeature: EntryWebViewFeature,
    private val sourceRefreshFeature: EntrySourceRefreshFeature,
    @AppCoroutineScope private val scope: CoroutineScope,
) {
    /** [chapter]'s page at its source; null when its source has none or it can't be found. */
    suspend fun page(chapter: EntryChapter): EntryChildWebViewResolution.Available? {
        val owner = getEntry.await(chapter.entryId) ?: return null
        return when (val page = webViewFeature.resolveChild(owner, chapter)) {
            is EntryChildWebViewResolution.Available -> page
            is EntryChildWebViewResolution.Failed -> {
                logcat(LogPriority.ERROR, page.cause) { "Failed to resolve a locked chapter's page" }
                null
            }
            is EntryChildWebViewResolution.Missing, is EntryChildWebViewResolution.Unsupported -> null
        }
    }

    /** Reads [chapter]'s entry's chapters from its source again, once the person is back from its [page]. */
    fun refreshAfterVisit(chapter: EntryChapter) {
        scope.launchIO {
            val owner = getEntry.await(chapter.entryId) ?: return@launchIO
            val _ = sourceRefreshFeature.refresh(
                EntrySourceRefreshRequest(entry = owner, fetchDetails = false, manual = true),
            )
        }
    }
}

/**
 * Opens a locked chapter's page with [openWebView] and reads its entry's chapters again once the person comes back, as
 * [EntryChildUnlocking] describes. Null where [openWebView] is: a page opened in a browser doesn't come back to the app.
 */
@Composable
fun rememberChildUnlocking(
    unlocking: EntryChildUnlocking,
    openWebView: ((EntryChildWebViewResolution.Available) -> Unit)?,
): ((EntryChapter) -> Unit)? {
    val visited = remember { mutableStateOf<EntryChapter?>(null) }
    val startVisit = rememberSourcePageReturn {
        visited.value?.let(unlocking::refreshAfterVisit)
        visited.value = null
    }
    val scope = rememberCoroutineScope()
    if (openWebView == null) return null
    return { chapter ->
        scope.launch {
            val page = unlocking.page(chapter) ?: return@launch
            visited.value = chapter
            startVisit()
            openWebView(page)
        }
    }
}
