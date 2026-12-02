package app.katari.entry.interactions.book.document.reader

import app.katari.entry.interactions.book.document.model.BookDocumentPosition

/**
 * One explicit reader navigation that must supersede viewport-anchor preservation. [centerLine] brings the target's
 * line to the middle of a scrolling viewport rather than its top, as a search match is shown.
 */
internal data class BookDocumentNavigationRequest(
    val id: Long,
    val chapterId: Long,
    val position: BookDocumentPosition,
    val sectionKey: String = chapterId.toString(),
    val alignToPassage: Boolean = false,
    val returnToOrigin: Boolean = false,
    val centerLine: Boolean = false,
)

internal fun BookDocumentNavigationRequest?.acceptsLocation(
    chapterId: Long,
    position: BookDocumentPosition,
    sectionKey: String = chapterId.toString(),
    restoredNavigationId: Long? = null,
): Boolean = this == null ||
    (
        this.chapterId == chapterId && this.sectionKey == sectionKey && this.position == position &&
            (!alignToPassage || restoredNavigationId == id)
        )

internal fun BookDocumentNavigationRequest?.afterAcceptedLocation(
    observedRequest: BookDocumentNavigationRequest?,
    chapterId: Long,
): BookDocumentNavigationRequest? {
    val currentRequest = this ?: return null
    return currentRequest.takeUnless {
        observedRequest != null &&
            currentRequest.id == observedRequest.id &&
            currentRequest.chapterId == chapterId
    }
}

/** A reader gesture supersedes an explicit navigation that has not finished restoring yet. */
internal fun BookDocumentNavigationRequest?.afterUserScrollStarted(): BookDocumentNavigationRequest? = null
