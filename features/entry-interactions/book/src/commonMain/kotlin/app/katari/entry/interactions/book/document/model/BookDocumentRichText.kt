package app.katari.entry.interactions.book.document.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One textual leaf with semantic links and inline styles.
 *
 * [range] is relative to the owning block's canonical text. Link and style ranges are relative to
 * [text].
 *
 * @property text exact leaf text.
 * @property range location of [text] in the owning block.
 * @property links typed link ranges relative to [text].
 * @property inlineStyles semantic style ranges relative to [text].
 */
@Serializable
internal data class BookDocumentRichText(
    val text: String,
    val range: BookDocumentTextRange,
    val links: List<BookDocumentLink> = emptyList(),
    val inlineStyles: List<BookDocumentInlineStyleRange> = emptyList(),
) {
    init {
        require(range.length == text.length) {
            "document rich-text range length must equal its text length"
        }
        require(links.all { it.endExclusive <= text.length }) {
            "document rich-text links must fit inside their text"
        }
        require(inlineStyles.all { it.endExclusive <= text.length }) {
            "document rich-text styles must fit inside their text"
        }
    }

    internal fun validateCanonicalText(blockText: String) {
        require(range.endExclusive <= blockText.length) {
            "document rich text must fit inside canonical block text"
        }
        require(
            blockText.regionMatches(
                thisOffset = range.start,
                other = text,
                otherOffset = 0,
                length = text.length,
            ),
        ) {
            "document rich text must match canonical block text"
        }
    }
}

/**
 * Validated image reference and its canonical alternative text.
 *
 * @property resourceId publication-scoped image resource identity.
 * @property alternativeText optional alternative text mapped into the owning figure block.
 * @property decorative whether the image is explicitly presentation-only and must stay silent.
 * @property size the size the book gives the image; without one it is as large as its pixels.
 */
@Serializable
internal data class BookDocumentImage(
    val resourceId: String,
    val alternativeText: BookDocumentRichText?,
    val size: BookDocumentImageSize = BookDocumentImageSize(),
    val decorative: Boolean = false,
) {
    init {
        require(resourceId.isNotBlank()) { "document image resource id must not be blank" }
        require(!decorative || alternativeText == null) {
            "a decorative document image must not expose alternative text"
        }
        require(alternativeText == null || alternativeText.text.isNotBlank()) {
            "document image alternative text must not be blank"
        }
    }
}

/**
 * The size a book gives an image. A side left out follows the image's own proportions.
 *
 * @property maxWidth largest width, which shrinks the image with its proportions.
 * @property maxHeight the same for the height.
 */
@Serializable
internal data class BookDocumentImageSize(
    val width: BookDocumentImageLength? = null,
    val height: BookDocumentImageLength? = null,
    val maxWidth: BookDocumentImageLength? = null,
    val maxHeight: BookDocumentImageLength? = null,
)

/** One side of a [BookDocumentImageSize]. */
@Serializable
internal sealed interface BookDocumentImageLength {
    /** Fixed, in density-independent pixels. */
    @Serializable
    @SerialName("dp")
    data class Dp(val value: Float) : BookDocumentImageLength {
        init {
            require(value in MIN_IMAGE_DP..MAX_IMAGE_DP) { "document image size is outside the supported range" }
        }
    }

    /** Growing with the reader's text, in em of its base text size. */
    @Serializable
    @SerialName("em")
    data class Em(val value: Float) : BookDocumentImageLength {
        init {
            require(value in MIN_IMAGE_EM..MAX_IMAGE_EM) { "document image size is outside the supported range" }
        }
    }

    /** A share of the room the image sits in. */
    @Serializable
    @SerialName("fraction")
    data class Fraction(val value: Float) : BookDocumentImageLength {
        init {
            require(value in MIN_IMAGE_FRACTION..1f) { "document image fraction is outside the supported range" }
        }
    }
}

internal const val MIN_IMAGE_DP = 1f
internal const val MAX_IMAGE_DP = 32_768f
internal const val MIN_IMAGE_EM = 0.1f
internal const val MAX_IMAGE_EM = 200f
internal const val MIN_IMAGE_FRACTION = 0.01f
