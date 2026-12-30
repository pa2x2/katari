package app.katari.entry.interactions.book.document.model

import kotlinx.serialization.Serializable

/**
 * Domain-neutral flow and language hints layered onto a semantic document block.
 *
 * @property float whether text after the block wraps around it.
 * @property listMarker bullet or number drawn beside the block's first line, in the room its list's box keeps at that
 * side, as the first block of a list item has.
 * @property clearsFloats whether the block starts below every float before it, as CSS `clear`.
 */
@Serializable
internal data class BookDocumentFlowStyle(
    val spacingBeforeEm: Float = 0f,
    val spacingAfterEm: Float = 0f,
    val lineHeightScale: Float = DEFAULT_LINE_HEIGHT_SCALE,
    val firstLineIndentEm: Float = 0f,
    val direction: BookDocumentTextDirection? = null,
    val languageTag: String? = null,
    val listMarker: String? = null,
    val float: BookDocumentFloat? = null,
    val clearsFloats: Boolean = false,
) {
    init {
        require(spacingBeforeEm in 0f..MAX_SPACING_EM && spacingAfterEm in 0f..MAX_SPACING_EM) {
            "document spacing is outside the supported range"
        }
        require(lineHeightScale in MIN_LINE_HEIGHT_SCALE..MAX_LINE_HEIGHT_SCALE) {
            "document line height is outside the supported range"
        }
        require(firstLineIndentEm in -MAX_INDENT_EM..MAX_INDENT_EM) {
            "document first-line indentation is outside the supported range"
        }
        require(listMarker == null || listMarker.isNotBlank()) { "document list marker must not be blank" }
        require(languageTag == null || languageTag.isNotBlank()) {
            "document language tag must not be blank"
        }
    }
}

internal const val MAX_SPACING_EM = 8f
private const val MAX_INDENT_EM = 8f
private const val MIN_LINE_HEIGHT_SCALE = 0.8f
private const val MAX_LINE_HEIGHT_SCALE = 3f
internal const val DEFAULT_LINE_HEIGHT_SCALE = 1.25f
