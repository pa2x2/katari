package app.katari.entry.interactions.book.preparation

import app.katari.book.api.BookContentDescriptor
import app.katari.entry.interactions.book.content.BookContentSession
import app.katari.entry.interactions.book.content.BookResourceMaterializationLimitException
import app.katari.entry.interactions.book.publication.BookFailure
import app.katari.entry.interactions.book.publication.BookFailureReason
import app.katari.entry.interactions.book.publication.BookLocator
import app.katari.entry.interactions.book.publication.BookPublication
import app.katari.entry.interactions.book.publication.BookPublicationModel
import app.katari.entry.interactions.book.publication.BookPublicationModelDescriptor
import dev.icerock.moko.resources.StringResource

/** Converts source-facing BOOK resources into one prepared publication model. */
internal interface BookContentPreparer {
    /** Stable identity used for diagnostics and deterministic registration. */
    val id: String

    /** Model family produced for every descriptor accepted by [supports]. */
    val outputModel: BookPublicationModelDescriptor

    fun supports(descriptor: BookContentDescriptor): Boolean

    suspend fun prepare(
        content: BookContentSession,
        onProgress: (BookOpeningProgress) -> Unit = {},
    ): BookPreparationResult
}

internal sealed interface BookPreparationResult {
    data class Success(val publication: PreparedBookPublication) : BookPreparationResult
    data class Failure(val failure: BookFailure) : BookPreparationResult

    /** See [BookRefusedException]. */
    data class Refused(val explanation: StringResource) : BookPreparationResult

    /** The book didn't come: whoever holds it failed with [error], so asking again may bring it. */
    data class Unavailable(val error: Throwable) : BookPreparationResult
}

/** What came of a content session that gave this error instead of the book. */
internal fun Throwable.bookNotGiven(): BookPreparationResult = when (this) {
    // The answer itself is wrong, and would be again
    is BookResourceMaterializationLimitException,
    is NoSuchElementException,
    is IllegalArgumentException,
    -> BookPreparationResult.Failure(
        BookFailure(BookFailureReason.MALFORMED_CONTENT, message ?: "The book resource is malformed"),
    )
    else -> BookPreparationResult.Unavailable(this)
}

/** Owns a prepared model and the runtime resources required to render it. */
internal interface PreparedBookPublication : AutoCloseable {
    val model: BookPublicationModel
    val publication: BookPublication
    val resourceLoader: BookPublicationResourceLoader

    /** Exact content identity used to decide whether a persisted locator can be restored. */
    val locatorRevision: String?
        get() = null

    /** Progress through this publication, independent of its position in the source catalogue. */
    fun progression(locator: BookLocator): Double? = locator.totalProgression ?: locator.progression

    fun validate(locator: BookLocator): Boolean

    suspend fun reconcileMigratedLocator(locator: BookLocator): BookLocator? =
        locator.takeIf(::validate)
}

/** Publication-scoped resources that must accompany the primary resource offline. */
internal interface BookPublicationResourceDependencies {
    val requiredResourceIds: Set<String>
    val resourceRequirements: Map<String, BookResourceRequirement>
        get() = emptyMap()
}

internal data class BookResourceRequirement(
    val acceptedMediaTypes: Set<String>,
    val maxBytes: Int,
    val contentKind: BookResourceContentKind,
) {
    init {
        require(acceptedMediaTypes.isNotEmpty()) { "required BOOK resource media types must not be empty" }
        require(acceptedMediaTypes.none(String::isBlank)) {
            "required BOOK resource media types must not be blank"
        }
        require(maxBytes > 0) { "required BOOK resource byte limit must be positive" }
    }
}

internal enum class BookResourceContentKind {
    DOCUMENT_IMAGE,
    FONT,
}
