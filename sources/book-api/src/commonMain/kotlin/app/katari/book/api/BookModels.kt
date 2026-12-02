package app.katari.book.api

import dev.drewhamilton.poko.Poko
import kotlinx.serialization.Serializable

/**
 * Processor-selection metadata for source-provided book content.
 *
 * @property format open identifier for the publication format.
 * @property profile optional format profile used to refine processor selection.
 * @property protection protection scheme identifier, or `none` for unprotected content.
 */
@Serializable
@Poko
class BookContentDescriptor(
    val format: String,
    val profile: String? = null,
    val protection: String = "none",
) {
    init {
        require(format.isNotBlank()) { "format must not be blank" }
        require(profile == null || profile.isNotBlank()) { "profile must not be blank" }
        require(protection.isNotBlank()) { "protection must not be blank" }
    }
}

/** Structured source-side reason that a resource may not currently be readable. */
@Serializable
enum class BookResourceAvailability {
    UNKNOWN,
    AVAILABLE,
    AUTHENTICATION_REQUIRED,
    PURCHASE_REQUIRED,
    UNSUPPORTED_APP_ACCESS,
    REMOVED,
    REGION_RESTRICTED,
}

/** Completeness and growth semantics of a source resource catalog. */
@Serializable
enum class BookCatalogCoverage {
    UNKNOWN,
    COMPLETE,
    PARTIAL,
    ONGOING,
}
