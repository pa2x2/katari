package app.katari.entry.interactions.book.reader

import app.katari.book.api.BookContentDescriptor
import app.katari.entry.interactions.book.download.VerifiedBookDownloadPackage
import app.katari.entry.interactions.book.processor.BookReaderRequest
import app.katari.entry.interactions.book.publication.BookFailure
import app.katari.entry.interactions.book.state.BookProgressIdentity
import app.katari.entry.interactions.book.state.progressIdentity
import app.katari.entry.interactions.source.EntrySignInPage
import app.katari.entry.interactions.source.EntryWebViewFeature
import app.katari.entry.interactions.viewer.missingsource.ViewedMissingSource
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

internal data class PreparedBookReaderRequest(
    val request: BookReaderRequest,
    val visibleEntry: Entry,
    val owner: Entry,
    val chapter: EntryChapter,
    val content: PreparedBookContent,
)

internal sealed interface PreparedBookContent {
    val descriptor: BookContentDescriptor

    fun progressIdentity(chapterId: Long): BookProgressIdentity

    data class Source(
        val source: UnifiedSource,
        val media: EntryMedia.Book,
    ) : PreparedBookContent {
        override val descriptor: BookContentDescriptor = media.descriptor

        override fun progressIdentity(chapterId: Long): BookProgressIdentity = media.progressIdentity(chapterId)
    }

    data class Downloaded(
        val download: VerifiedBookDownloadPackage,
    ) : PreparedBookContent {
        override val descriptor: BookContentDescriptor = download.manifest.descriptor

        override fun progressIdentity(chapterId: Long): BookProgressIdentity =
            download.manifest.progressIdentity(chapterId)
    }
}

internal sealed interface BookReaderPrepareResult {
    data class Success(val request: PreparedBookReaderRequest) : BookReaderPrepareResult

    /** [sourceChapter] is set when the source failed to give the chapter, which its page in WebView may fix. */
    data class Failure(
        val failure: BookFailure,
        val canRetry: Boolean,
        val sourceChapter: SourceChapter? = null,
        val missingSource: ViewedMissingSource? = null,
    ) : BookReaderPrepareResult
}

/**
 * [cause] is what the source failed with. [inSourceWords] is whether the failure's message is what the source wrote,
 * rather than Katari's words for it.
 */
internal data class SourceChapter(
    val owner: Entry,
    val chapter: EntryChapter,
    val sourceName: String,
    val cause: Throwable,
    val inSourceWords: Boolean,
) {
    /** The sign-in page the source asked for when it failed to give the chapter; null when it asked for none. */
    fun signIn(webViewFeature: EntryWebViewFeature): EntrySignInPage? =
        webViewFeature.resolveSignIn(owner.source, cause)
}

internal sealed interface BookReaderOpenResult {
    data class Success(val session: OpenedBookReaderSession) : BookReaderOpenResult
    data class Failure(
        val failure: BookFailure,
        val canRetry: Boolean,
        /** Set like [BookReaderPrepareResult.Failure.sourceChapter]. */
        val sourceChapter: SourceChapter? = null,
        val missingSource: ViewedMissingSource? = null,
    ) : BookReaderOpenResult
}
