package app.katari.entry.interactions.book.document.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/**
 * Validated presentation hints for a semantic block.
 *
 * @property alignment optional logical text alignment.
 * @property whiteSpace whitespace handling.
 * Background, borders, padding and margins of the element a block came from belong to the
 * [BookDocumentBox] around it, not to the block.
 *
 * @property foregroundArgb optional ARGB foreground color.
 * @property spacingBeforeEm bounded spacing before the block in em units.
 * @property spacingAfterEm bounded spacing after the block in em units.
 * @property lineHeightScale bounded line-height multiplier.
 * @property firstLineIndentEm bounded first-line indentation in em units.
 * @property direction optional logical text direction.
 * @property languageTag optional declared language context for accessibility.
 * @property fontFamily optional generic or publication-resource font family.
 * @property fontSizeScale bounded relative font size.
 * @property bold whether the complete block is semantically bold.
 * @property italic whether the complete block is italic.
 * @property letterSpacingEm extra space between letters in em units.
 * @property wordSpacingEm extra space between words in em units.
 * @property textTransform optional case change applied when drawing.
 * @property smallCaps whether lowercase letters are drawn as small capitals.
 * @property textShadow optional shadow behind the text.
 * @property flow spacing, line height, indentation, direction and language of the block.
 */
@Serializable
internal data class BookDocumentStyle(
    val alignment: BookDocumentAlignment? = null,
    val whiteSpace: BookDocumentWhiteSpace = BookDocumentWhiteSpace.NORMAL,
    val foregroundArgb: Long? = null,
    val fontFamily: BookDocumentFontFamily? = null,
    val fontSizeScale: Float = 1f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val letterSpacingEm: Float = 0f,
    val wordSpacingEm: Float = 0f,
    val textTransform: BookDocumentTextTransform? = null,
    val smallCaps: Boolean = false,
    val textShadow: BookDocumentShadow? = null,
    val flow: BookDocumentFlowStyle = BookDocumentFlowStyle(),
) {
    val spacingBeforeEm: Float get() = flow.spacingBeforeEm
    val spacingAfterEm: Float get() = flow.spacingAfterEm
    val lineHeightScale: Float get() = flow.lineHeightScale
    val firstLineIndentEm: Float get() = flow.firstLineIndentEm
    val direction: BookDocumentTextDirection? get() = flow.direction
    val languageTag: String? get() = flow.languageTag

    init {
        require(foregroundArgb == null || foregroundArgb in 0..MAX_ARGB) {
            "document foreground color must be ARGB"
        }
        require(fontSizeScale in MIN_FONT_SCALE..MAX_FONT_SCALE) {
            "document font scale is outside the supported range"
        }
        require(letterSpacingEm in MIN_LETTER_SPACING_EM..MAX_LETTER_SPACING_EM) {
            "document letter spacing is outside the supported range"
        }
        require(wordSpacingEm in MIN_WORD_SPACING_EM..MAX_WORD_SPACING_EM) {
            "document word spacing is outside the supported range"
        }
        require(textShadow?.inset != true) { "document text shadow cannot be inset" }
    }
}

/**
 * One inline semantic style range relative to a rich-text leaf.
 *
 * @property start inclusive UTF-16 offset.
 * @property endExclusive exclusive UTF-16 offset.
 * @property style semantic style applied to the range.
 */
@Serializable
internal data class BookDocumentInlineStyleRange(
    val start: Int,
    val endExclusive: Int,
    val style: BookDocumentInlineStyle,
) {
    init {
        require(start >= 0) { "document inline style start must not be negative" }
        require(endExclusive > start) { "document inline style range must not be empty" }
        require(style.hasEffect()) { "document inline style must change at least one property" }
    }

    internal fun shifted(offset: Int): BookDocumentInlineStyleRange =
        copy(start = start + offset, endExclusive = endExclusive + offset)

    /**
     * This range cut to [from] until [to], or null when they don't overlap. A cut [BookDocumentInlineStyle.reading]
     * keeps the share of its characters that goes with the part of its base that stays, so a base split across lines
     * or pages shows each part's own share; a part whose share is empty keeps no reading.
     */
    fun clipped(from: Int, to: Int): BookDocumentInlineStyleRange? {
        val clippedStart = maxOf(start, from)
        val clippedEnd = minOf(endExclusive, to)
        if (clippedEnd <= clippedStart) return null
        val reading = style.reading
        if (reading == null || (clippedStart == start && clippedEnd == endExclusive)) {
            return copy(start = clippedStart, endExclusive = clippedEnd)
        }
        val baseLength = (endExclusive - start).toFloat()
        val share = reading.substring(
            (reading.length * (clippedStart - start) / baseLength).roundToInt(),
            (reading.length * (clippedEnd - start) / baseLength).roundToInt(),
        ).takeIf(String::isNotBlank)
        val style = style.copy(reading = share).takeIf(BookDocumentInlineStyle::hasEffect) ?: return null
        return BookDocumentInlineStyleRange(clippedStart, clippedEnd, style)
    }
}

/**
 * Complete supported inline semantic style.
 *
 * @property foregroundArgb optional ARGB foreground color.
 * @property backgroundArgb optional ARGB background color.
 * @property fontFamily optional generic or publication-resource font family.
 * @property fontSizeScale optional bounded relative font size.
 * @property bold strong or bold emphasis.
 * @property italic italic or semantic emphasis.
 * @property underline underlined text.
 * @property strikethrough struck text.
 * @property subscript subscript text.
 * @property superscript superscript text.
 * @property code inline code text.
 * @property small semantically small text.
 * @property letterSpacingEm optional extra space between letters in em units.
 * @property textTransform optional case change applied when drawing.
 * @property smallCaps whether lowercase letters are drawn as small capitals.
 * @property textShadow optional shadow behind the text.
 * @property reading optional reading of the range, such as the furigana of a word, shown above it and never part of the
 *   text (a ruby annotation).
 * @property emphasisMark optional mark shown above each character of the range, such as the dots Japanese text
 *   emphasises with (CSS `text-emphasis`).
 * @property languageTag optional declared language for this range.
 * @property direction optional declared direction for this range.
 * @property textContext declared language and direction of this range.
 */
@Serializable
internal data class BookDocumentInlineStyle(
    val foregroundArgb: Long? = null,
    val backgroundArgb: Long? = null,
    val fontFamily: BookDocumentFontFamily? = null,
    val fontSizeScale: Float? = null,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val subscript: Boolean = false,
    val superscript: Boolean = false,
    val code: Boolean = false,
    val small: Boolean = false,
    val letterSpacingEm: Float? = null,
    val textTransform: BookDocumentTextTransform? = null,
    val smallCaps: Boolean = false,
    val textShadow: BookDocumentShadow? = null,
    val reading: String? = null,
    val emphasisMark: String? = null,
    val textContext: BookDocumentTextContext = BookDocumentTextContext(),
) {
    val languageTag: String? get() = textContext.languageTag
    val direction: BookDocumentTextDirection? get() = textContext.direction

    init {
        require(foregroundArgb == null || foregroundArgb in 0..MAX_ARGB) {
            "document inline foreground color must be ARGB"
        }
        require(backgroundArgb == null || backgroundArgb in 0..MAX_ARGB) {
            "document inline background color must be ARGB"
        }
        require(fontSizeScale == null || fontSizeScale in MIN_FONT_SCALE..MAX_FONT_SCALE) {
            "document inline font scale is outside the supported range"
        }
        require(!subscript || !superscript) {
            "document inline style cannot be both subscript and superscript"
        }
        require(letterSpacingEm == null || letterSpacingEm in MIN_LETTER_SPACING_EM..MAX_LETTER_SPACING_EM) {
            "document inline letter spacing is outside the supported range"
        }
        require(textShadow?.inset != true) { "document inline text shadow cannot be inset" }
        require(reading == null || reading.isNotBlank()) { "document inline reading must not be blank" }
        require(emphasisMark == null || emphasisMark.isNotBlank()) {
            "document inline emphasis mark must not be blank"
        }
    }

    internal fun hasEffect(): Boolean =
        foregroundArgb != null ||
            backgroundArgb != null ||
            fontFamily != null ||
            fontSizeScale != null ||
            bold ||
            italic ||
            underline ||
            strikethrough ||
            subscript ||
            superscript ||
            code ||
            small ||
            letterSpacingEm != null ||
            textTransform != null ||
            smallCaps ||
            textShadow != null ||
            reading != null ||
            emphasisMark != null ||
            !textContext.isEmpty
}

/** Logical text alignment. */
@Serializable
internal enum class BookDocumentAlignment {
    START,
    CENTER,
    END,

    /** Start-aligned lines stretched to both edges, except the last line of a paragraph. */
    JUSTIFY,
}

/** Explicit logical direction for semantic document text. */
@Serializable
internal enum class BookDocumentTextDirection {
    LEFT_TO_RIGHT,
    RIGHT_TO_LEFT,
}

/** Canonical whitespace handling. */
@Serializable
internal enum class BookDocumentWhiteSpace {
    NORMAL,
    PRE_WRAP,
    PRE,
}

/**
 * Validated border decoration.
 *
 * @property widthDp bounded width in density-independent pixels.
 * @property colorArgb optional ARGB color.
 * @property style supported border style.
 */
@Serializable
internal data class BookDocumentBorder(
    val widthDp: Float,
    val colorArgb: Long?,
    val style: BookDocumentBorderStyle,
) {
    init {
        require(widthDp in 0.5f..8f) { "document border width is outside the supported range" }
        require(colorArgb == null || colorArgb in 0..MAX_ARGB) {
            "document border color must be ARGB"
        }
    }
}

/** Supported border styles, named as in CSS. */
@Serializable
internal enum class BookDocumentBorderStyle {
    SOLID,
    DASHED,
    DOTTED,
    DOUBLE,
    GROOVE,
    RIDGE,
    INSET,
    OUTSET,
}

/** Case change applied to text when it is drawn; the canonical text keeps its authored case. */
@Serializable
internal enum class BookDocumentTextTransform {
    UPPERCASE,
    LOWERCASE,
    CAPITALIZE,
}

/** Validated font family reference. */
@Serializable
internal sealed interface BookDocumentFontFamily {

    /**
     * Platform-independent generic family.
     *
     * @property family generic family category.
     */
    @Serializable
    @SerialName("generic")
    data class Generic(val family: GenericFamily) : BookDocumentFontFamily

    /**
     * Publication-scoped validated font resource.
     *
     * @property resourceId non-blank resource identity.
     */
    @Serializable
    @SerialName("resource")
    data class Resource(val resourceId: String) : BookDocumentFontFamily {
        init {
            require(resourceId.isNotBlank()) { "document font resource id must not be blank" }
        }
    }

    /** Generic font family categories. */
    @Serializable
    enum class GenericFamily {
        SERIF,
        SANS_SERIF,
        MONOSPACE,
    }
}

private const val MAX_ARGB = 0xFFFF_FFFFL
private const val MIN_LETTER_SPACING_EM = -0.5f
private const val MAX_LETTER_SPACING_EM = 2f
private const val MIN_WORD_SPACING_EM = -0.5f
private const val MAX_WORD_SPACING_EM = 2f
private const val MIN_FONT_SCALE = 0.75f
private const val MAX_FONT_SCALE = 1.5f
