package app.katari.entry.interactions.book.reader.failure

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.book.publication.BookFailureReason
import app.katari.entry.interactions.runtime.usage.WaitsOnUser
import app.katari.entry.interactions.source.EntrySignInPage
import app.katari.entry.interactions.viewer.missingsource.MissingSourceFix
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.AccountCircle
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
 * A source that answers only once the person signs in gives [signIn], which [onSignIn] opens in its place; a missing
 * one is brought back by [fix], after which the chapter opens by itself.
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
    signIn: EntrySignInPage? = null,
    onSignIn: ((EntrySignInPage) -> Unit)? = null,
    fix: MissingSourceFix? = null,
) {
    WaitsOnUser()
    val bookCannotOpen = reason == BookFailureReason.PROCESSOR_UNAVAILABLE ||
        reason == BookFailureReason.FORMAT_UNSUPPORTED
    // A book that is always one chapter opens from a list, with no page of its own behind it
    val isSingleTitle = heading != null && heading.chapterName == null
    val actions = buildList {
        if (signIn != null) {
            onSignIn?.let { open ->
                add(
                    ProblemAction(
                        mokoStringResource(MR.strings.action_sign_in),
                        { open(signIn) },
                        MaterialSymbols.Rounded.AccountCircle,
                    ),
                )
            }
        }
        fix?.action?.let(::add)
        onRetry?.takeIf { fix == null }?.let {
            add(ProblemAction(mokoStringResource(MR.strings.action_retry), it, MaterialSymbols.Rounded.Refresh))
        }
        if (signIn == null) {
            onOpenWebView?.let {
                add(ProblemAction(mokoStringResource(MR.strings.action_web_view), it, MaterialSymbols.Rounded.Public))
            }
        }
        if (isEmpty() || fix != null) {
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
        message = signIn?.let { mokoStringResource(MR.strings.sign_in_to, it.sourceName) } ?: fix?.message ?: message,
        navigateUp = onClose,
        actions = actions,
        title = heading?.bookTitle,
        subtitle = heading?.chapterName,
        attribution = sourceName.takeIf { signIn == null }
            ?.let { stringResource(MR.strings.book_reader_failure_source_message, it) },
    )
}
