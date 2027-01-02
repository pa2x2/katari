package eu.kanade.tachiyomi.ui.reader

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import app.katari.core.metro.metroGraph
import app.katari.entry.interactions.media.session.ViewerScreenNames
import app.katari.entry.interactions.reader.window.MangaReader
import app.katari.entry.interactions.reader.window.MangaReaderRequest
import app.katari.entry.interactions.runtime.EntryInteractionActivityGraph
import app.katari.entry.interactions.viewer.window.ViewerActivity
import app.katari.telemetry.NamedScreen
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/** Android's window for the manga reader ([MangaReader]). */
internal class ReaderActivity : ViewerActivity(), NamedScreen {
    override val shownScreenName get() = ViewerScreenNames.MANGA_READER

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = MangaReaderRequest(
            entryId = intent.getLongExtra(EXTRA_MANGA, NO_ID),
            chapterId = intent.getLongExtra(EXTRA_CHAPTER, NO_ID),
            pageIndex = intent.getIntExtra(EXTRA_PAGE, NO_PAGE).takeIf { it != NO_PAGE },
        )
        if (request.entryId == NO_ID || request.chapterId == NO_ID) {
            finish()
            return
        }
        // Incognito mode is turned off from its notification, over the reader it was on for
        metroGraph<EntryInteractionActivityGraph>().readerBasePreferences.incognitoMode.changes()
            .drop(1)
            .onEach { on -> if (!on) finish() }
            .launchIn(lifecycleScope)
        val reader = metroGraph<MangaReaderGraph>().mangaReader
        setViewerContent { navigation, window -> reader.Content(request, navigation, window) }
    }

    companion object {
        private const val EXTRA_MANGA = "manga"
        private const val EXTRA_CHAPTER = "chapter"
        private const val EXTRA_PAGE = "page"
        private const val NO_ID = -1L
        private const val NO_PAGE = -1

        internal fun newIntent(context: Context, request: MangaReaderRequest): Intent =
            Intent(context, ReaderActivity::class.java).apply {
                putExtra(EXTRA_MANGA, request.entryId)
                putExtra(EXTRA_CHAPTER, request.chapterId)
                request.pageIndex?.let { putExtra(EXTRA_PAGE, it) }
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
    }
}
