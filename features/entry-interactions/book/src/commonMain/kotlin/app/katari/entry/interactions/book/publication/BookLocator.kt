package app.katari.entry.interactions.book.publication

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Processor-independent persisted reading location with namespaced precision extensions.
 *
 * @property resourceId publication resource containing this location.
 * @property progression normalized progression within the resource.
 * @property totalProgression normalized progression through the publication.
 * @property logicalPosition optional one-based logical position such as a page number.
 * @property fragments processor-defined stable location fragments.
 * @property textContext bounded surrounding text used for revision reconciliation.
 * @property extensions namespaced processor-specific precision data.
 */
@Serializable
internal data class BookLocator(
    val resourceId: String,
    val progression: Double? = null,
    val totalProgression: Double? = null,
    val logicalPosition: Int? = null,
    val fragments: List<String> = emptyList(),
    val textContext: BookTextContext? = null,
    val extensions: Map<String, JsonElement> = emptyMap(),
) {
    init {
        require(resourceId.isNotBlank()) { "resourceId must not be blank" }
        require(progression == null || (progression.isFinite() && progression in 0.0..1.0)) {
            "progression must be finite and between 0 and 1"
        }
        require(totalProgression == null || (totalProgression.isFinite() && totalProgression in 0.0..1.0)) {
            "totalProgression must be finite and between 0 and 1"
        }
        require(logicalPosition == null || logicalPosition >= 1) { "logicalPosition must be at least 1" }
        require(fragments.none(String::isBlank)) { "locator fragments must not be blank" }
        require(extensions.keys.none(String::isBlank)) { "locator extension names must not be blank" }
    }
}

/**
 * Bounded text surrounding a locator, used for revision reconciliation.
 *
 * @property before text immediately before the selected location.
 * @property highlight text at the selected location.
 * @property after text immediately after the selected location.
 */
@Serializable
internal data class BookTextContext(
    val before: String? = null,
    val highlight: String? = null,
    val after: String? = null,
) {
    init {
        require(listOfNotNull(before, highlight, after).all { it.length <= MAX_LENGTH }) {
            "text context fields must not exceed $MAX_LENGTH characters"
        }
    }

    /** Text-context safety limits. */
    companion object {
        /** Maximum length of each text-context field. */
        const val MAX_LENGTH = 256
    }
}
