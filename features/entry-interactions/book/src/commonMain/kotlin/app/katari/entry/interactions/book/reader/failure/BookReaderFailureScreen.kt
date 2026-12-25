package app.katari.entry.interactions.book.reader.failure

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.book.publication.BookFailureReason
import app.katari.entry.interactions.runtime.usage.WaitsOnUser
import app.katari.entry.interactions.viewer.missingsource.MissingSourceFix
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Public
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemScreen
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.i18n.stringResource as mokoStringResource

/**
 * Says why a book reader couldn't open a chapter. [sourceName] is set when [message] is the source's own, such as a
 * chapter it keeps locked; [onOpenWebView] leads to the source's page for it, after trying again with [onRetry].
 * [fix] does what the source needs first, such as signing in to it, in that page's place; a missing source is brought
 * back by [missing]. After either the chapter opens by itself.
 */
@Composable
internal fun BookReaderFailureScreen(
    reason: BookFailureReason,
    message: String,
    heading: BookReaderChapterHeading?,
    onClose: () -> Unit,
    onRetry: (() -> Unit)?,
    sourceName: String? = null,
    onOpenWebView: (() -> Unit)? = null,
    fix: ProblemAction? = null,
    missing: MissingSourceFix? = null,
) {
    WaitsOnUser()
    val bookCannotOpen = reason == BookFailureReason.PROCESSOR_UNAVAILABLE ||
        reason == BookFailureReason.FORMAT_UNSUPPORTED
    // A book that is always one chapter opens from a list, with no page of its own behind it
    val isSingleTitle = heading != null && heading.chapterName == null
    val actions = buildList {
        fix?.let(::add)
        missing?.action?.let(::add)
        onRetry?.takeIf { missing == null }?.let {
            add(ProblemAction(mokoStringResource(MR.strings.action_retry), it, MaterialSymbols.Rounded.Refresh))
        }
        if (fix == null) {
            onOpenWebView?.let {
                add(ProblemAction(mokoStringResource(MR.strings.action_web_view), it, MaterialSymbols.Rounded.Public))
            }
        }
        if (isEmpty() || missing != null) {
            add(
                ProblemAction(
                    stringResource(if (isSingleTitle) MR.strings.action_close else MR.strings.book_reader_back_to_book),
                    onClose,
                ),
            )
        }
    }
    ProblemScreen(
        heading = when {
            bookCannotOpen -> stringResource(MR.strings.book_reader_failure_book)
            isSingleTitle -> stringResource(MR.strings.open_failed_named, heading.bookTitle)
            else -> stringResource(MR.strings.transition_chapter_failed)
        },
        message = missing?.message ?: message,
        navigateUp = onClose,
        actions = actions,
        title = heading?.bookTitle,
        subtitle = heading?.chapterName,
        attribution = sourceName?.let { stringResource(MR.strings.book_reader_failure_source_message, it) },
    )
}
