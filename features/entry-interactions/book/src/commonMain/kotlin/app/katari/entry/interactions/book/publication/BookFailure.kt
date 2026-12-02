package app.katari.entry.interactions.book.publication

import kotlinx.serialization.Serializable

/**
 * Structured processor/content failure suitable for the generic BOOK host.
 *
 * @property reason stable failure category.
 * @property message actionable user-facing failure detail.
 */
@Serializable
internal data class BookFailure(
    val reason: BookFailureReason,
    val message: String,
) {
    init {
        require(message.isNotBlank()) { "failure message must not be blank" }
    }
}

/** Stable categories of BOOK processor and content failures. */
@Serializable
internal enum class BookFailureReason {
    CONTENT_UNAVAILABLE,
    FORMAT_UNSUPPORTED,
    MALFORMED_CONTENT,
    PROCESSOR_UNAVAILABLE,
    CANCELLED,
}
