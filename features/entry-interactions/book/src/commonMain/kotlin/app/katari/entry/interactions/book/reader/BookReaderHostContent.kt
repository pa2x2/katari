package app.katari.entry.interactions.book.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import app.katari.entry.interactions.book.reader.failure.BookReaderChapterHeading
import app.katari.entry.interactions.book.reader.failure.BookReaderFailureScreen
import app.katari.entry.interactions.runtime.usage.ProvideReadingSessionReport
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.interactions.viewer.arrival.ChapterDownloadDialog
import app.katari.entry.interactions.viewer.missingsource.missingSourceFix
import app.katari.entry.ui.source.rememberSourceFixer
import tachiyomi.i18n.*

/** What [controller] shows while a book opens: loading, the choice of reader, or why it couldn't open. */
@Composable
internal fun BookReaderHostContent(
    controller: BookReaderHostController,
    onClose: () -> Unit,
    onOpenWebView: (SourceChapter, EntryChildWebViewResolution.Available) -> Unit,
) = ProvideReadingSessionReport(controller.sessionReport) {
    val sourceFixer = rememberSourceFixer(controller::retry)
    when (val state = controller.state) {
        null -> {
            BookReaderLoadingScreen(controller.progress, onClose)
            ChapterDownloadDialog(
                controller.downloadQuestion,
                MR.strings.download_chapter_question,
                onCancel = onClose,
            )
        }
        is BookReaderHostState.Unavailable -> {
            val sourceChapter = state.sourceChapter
            val webView = remember(sourceChapter) { sourceChapter?.let(controller::resolveWebView) }
            val heading by produceState<BookReaderChapterHeading?>(null) { value = controller.loadHeading() }
            val missing = state.missingSource?.let { missingSourceFix(it, onFixed = controller::retry) }
            BookReaderFailureScreen(
                reason = state.failure.reason,
                message = state.failure.message,
                heading = heading,
                onClose = onClose,
                onRetry = controller::retry.takeIf { state.canRetry },
                sourceName = sourceChapter?.sourceName?.takeIf { sourceChapter.inSourceWords },
                onOpenWebView = if (sourceChapter != null && webView != null) {
                    { onOpenWebView(sourceChapter, webView) }
                } else {
                    null
                },
                fix = sourceChapter?.fix?.let(sourceFixer::action),
                missing = missing,
            )
        }
        is BookReaderHostState.ChoiceRequired -> BookProcessorChooserDialog(
            state = state,
            onChoose = controller::choose,
            onClose = onClose,
        )
        is BookReaderHostState.ReaderSelected -> Unit
    }
}
