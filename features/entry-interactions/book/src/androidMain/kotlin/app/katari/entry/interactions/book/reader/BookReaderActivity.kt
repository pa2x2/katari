package app.katari.entry.interactions.book.reader

import android.content.Context
import android.content.Intent
import android.os.Bundle
import app.katari.core.metro.metroGraph
import app.katari.entry.interactions.media.session.ViewerScreenNames
import app.katari.entry.interactions.reader.window.BookReader
import app.katari.entry.interactions.reader.window.BookReaderWindowRequest
import app.katari.entry.interactions.viewer.window.ViewerActivity
import app.katari.telemetry.NamedScreen

/** Android's window for the book reader ([BookReader]). */
internal class BookReaderActivity : ViewerActivity(), NamedScreen {
    override val shownScreenName get() = ViewerScreenNames.BOOK_READER

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = BookReaderWindowRequest(
            entryId = intent.getLongExtra(EXTRA_ENTRY_ID, NO_ID),
            chapterId = intent.getLongExtra(EXTRA_CHAPTER_ID, NO_ID),
        )
        val reader = metroGraph<BookReaderGraph>().bookReader
        setViewerContent { navigation, window -> reader.Content(request, navigation, window) }
    }

    companion object {
        private const val EXTRA_ENTRY_ID = "entry_id"
        private const val EXTRA_CHAPTER_ID = "chapter_id"
        private const val NO_ID = -1L

        fun newIntent(context: Context, request: BookReaderWindowRequest): Intent =
            Intent(context, BookReaderActivity::class.java).apply {
                putExtra(EXTRA_ENTRY_ID, request.entryId)
                putExtra(EXTRA_CHAPTER_ID, request.chapterId)
            }
    }
}
