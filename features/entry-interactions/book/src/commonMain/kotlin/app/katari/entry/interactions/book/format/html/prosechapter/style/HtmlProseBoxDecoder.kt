package app.katari.entry.interactions.book.format.html.prosechapter.style

import app.katari.entry.interactions.book.document.model.BookDocumentBorder
import app.katari.entry.interactions.book.document.model.BookDocumentBorderStyle
import app.katari.entry.interactions.book.document.model.BookDocumentBoxBorders
import app.katari.entry.interactions.book.document.model.BookDocumentBoxMeaning
import app.katari.entry.interactions.book.document.model.BookDocumentBoxPosition
import app.katari.entry.interactions.book.document.model.BookDocumentBoxStyle
import app.katari.entry.interactions.book.document.model.BookDocumentCorners
import app.katari.entry.interactions.book.document.model.BookDocumentInsets
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import app.katari.entry.interactions.book.document.model.BookDocumentTextDirection
import app.katari.entry.interactions.book.document.model.MARGIN_FRACTIONS
import app.katari.entry.interactions.book.document.model.MAX_SPACING_EM
import app.katari.entry.interactions.book.format.html.prosechapter.css.CssLength
import app.katari.entry.interactions.book.format.html.prosechapter.css.cssComponents
import app.katari.entry.interactions.book.format.html.prosechapter.css.isTransparentColor
import app.katari.entry.interactions.book.format.html.prosechapter.css.parseCssColor
import app.katari.entry.interactions.book.format.html.prosechapter.css.parseCssLength
import org.jsoup.nodes.Element

/**
 * Decodes the box an element with the text style [style] draws or the room it takes, or null when it has neither.
 *
 * Vertical margins belong to the box of a [container], because its blocks come from its children, and to a box framed
 * above or below, which they stay outside of. Those of any other element are left to its block.
 */
internal fun Element.documentBoxStyle(style: BookDocumentStyle, container: Boolean): BookDocumentBoxStyle? {
    val properties = documentStyleProperties()
    val rightToLeft = style.direction == BookDocumentTextDirection.RIGHT_TO_LEFT
    val meaning = when (normalName()) {
        "ul", "ol" -> BookDocumentBoxMeaning.LIST
        "blockquote" -> BookDocumentBoxMeaning.QUOTE
        else -> null
    }
    val margins = SIDES.associateWith { side -> properties["margin-$side"] }
    val width = parseCssLength(properties["width"])
    val maxWidth = parseCssLength(properties["max-width"])
    val padding = SIDES.map { side -> properties["padding-$side"].toSpacingEm() }.toInsets()
    val decoded = BookDocumentBoxStyle(
        backgroundArgb = properties["background-color"].toArgb()?.takeUnless(Long::isTransparentColor),
        backgroundGradient = properties["background-image"].toGradient(),
        borders = BookDocumentBoxBorders(
            top = properties.toBorder("top"),
            right = properties.toBorder("right"),
            bottom = properties.toBorder("bottom"),
            left = properties.toBorder("left"),
        ),
        cornerRadiiDp = BookDocumentCorners(
            topLeft = properties["border-top-left-radius"].toRadius(),
            topRight = properties["border-top-right-radius"].toRadius(),
            bottomRight = properties["border-bottom-right-radius"].toRadius(),
            bottomLeft = properties["border-bottom-left-radius"].toRadius(),
        ),
        paddingEm = when (normalName()) {
            "ul", "ol" -> padding.withMarkerRoom(this, rightToLeft)
            // A rule drawn as a strip of colour has only its height
            "hr" -> padding.copy(top = (padding.top + properties["height"].toSpacingEm()).coerceAtMost(MAX_SPACING_EM))
            else -> padding
        },
        marginEm = SIDES.map { side -> margins[side].toSpacingEm() }.toInsets()
            .withRoomFor(style.firstLineIndentEm * style.fontSizeScale, margins, rightToLeft),
        leftMarginFraction = margins["left"].toMarginFraction(),
        rightMarginFraction = margins["right"].toMarginFraction(),
        position = when {
            !margins["left"].isAuto() -> BookDocumentBoxPosition.START
            margins["right"].isAuto() -> BookDocumentBoxPosition.CENTER
            else -> BookDocumentBoxPosition.END
        },
        maxWidthEm = listOfNotNull(width?.toEm(), maxWidth?.toEm()).minOrNull()?.coerceIn(MIN_WIDTH_EM, MAX_WIDTH_EM),
        widthFraction = listOfNotNull(width.fraction(), maxWidth.fraction()).minOrNull()
            ?.takeIf { it < 1f }
            ?.coerceAtLeast(MIN_FRACTION),
        fitContent = properties["width"]?.lowercase() in FIT_CONTENT_WIDTHS ||
            properties["display"]?.lowercase() in FIT_CONTENT_DISPLAYS,
        shadows = properties["box-shadow"].toBoxShadows(MAX_SHADOWS),
        meaning = meaning,
    )
    val box = if (container || decoded.framed) {
        decoded
    } else {
        decoded.copy(marginEm = decoded.marginEm.copy(top = 0f, bottom = 0f))
    }
    // A position only shows in a box narrower than its row
    return box.takeIf { it != BookDocumentBoxStyle(position = it.position, cornerRadiiDp = it.cornerRadiiDp) }
}

/** Whether a leaf element's vertical margins stay outside of [this] box around it, rather than around its block. */
internal val BookDocumentBoxStyle.framed: Boolean
    get() = decorated || framedAbove || framedBelow

private fun Map<String, String>.toBorder(side: String): BookDocumentBorder? {
    val style = when (get("border-$side-style")?.trim()?.lowercase()) {
        "solid" -> BookDocumentBorderStyle.SOLID
        "dashed" -> BookDocumentBorderStyle.DASHED
        "dotted" -> BookDocumentBorderStyle.DOTTED
        "double" -> BookDocumentBorderStyle.DOUBLE
        "groove" -> BookDocumentBorderStyle.GROOVE
        "ridge" -> BookDocumentBorderStyle.RIDGE
        "inset" -> BookDocumentBorderStyle.INSET
        "outset" -> BookDocumentBorderStyle.OUTSET
        else -> return null
    }
    val width = when (val value = get("border-$side-width")?.trim()?.lowercase()) {
        null, "medium" -> MEDIUM_BORDER_DP
        "thin" -> THIN_BORDER_DP
        "thick" -> THICK_BORDER_DP
        else -> parseCssLength(value)?.toDp() ?: MEDIUM_BORDER_DP
    }
    if (width <= 0f) return null
    val color = get("border-$side-color").toArgb()
    if (color?.isTransparentColor() == true) return null
    return BookDocumentBorder(width.coerceIn(MIN_BORDER_DP, MAX_BORDER_DP), color, style)
}

// An elliptical corner ("8px 4px") is drawn circular with its horizontal radius.
private fun String?.toRadius(): Float =
    this?.cssComponents()?.firstOrNull()?.let(::parseCssLength)?.toDp()?.coerceIn(0f, MAX_RADIUS_DP) ?: 0f

private fun String?.toSpacingEm(): Float = parseCssLength(this)?.toEm()?.coerceIn(0f, MAX_SPACING_EM) ?: 0f

private fun String?.toMarginFraction(): Float = parseCssLength(this).fraction()?.coerceIn(MARGIN_FRACTIONS) ?: 0f

/**
 * A first line pulled back into a margin given as a percentage, as notes and bibliographies set theirs, needs that
 * margin to stay as wide as the pull in a narrow column or large text, so the pull is the least the margin takes.
 */
private fun BookDocumentInsets.withRoomFor(
    firstLineIndentEm: Float,
    margins: Map<String, String?>,
    rightToLeft: Boolean,
): BookDocumentInsets {
    if (firstLineIndentEm >= 0f) return this
    val room = (-firstLineIndentEm).coerceAtMost(MAX_SPACING_EM)
    return copy(
        left = if (margins["left"].toMarginFraction() > 0f) room else left,
        right = if (margins["right"].toMarginFraction() > 0f && rightToLeft) room else right,
    )
}

/**
 * The markers of a list stand in its padding, at the side its text starts from. Pages without any let them stand in
 * the page's own margin, which the reader keeps for itself.
 */
private fun BookDocumentInsets.withMarkerRoom(list: Element, rightToLeft: Boolean): BookDocumentInsets {
    val room = if (list.showsListMarkers()) MIN_MARKER_ROOM_EM else 0f
    return if (rightToLeft) {
        copy(left = right, right = maxOf(left, right, room))
    } else {
        copy(left = maxOf(left, room))
    }
}

private fun String?.isAuto(): Boolean = this?.trim().equals("auto", ignoreCase = true)

private fun CssLength?.fraction(): Float? = (this as? CssLength.Percent)?.value?.div(100f)

private fun List<Float>.toInsets() = BookDocumentInsets(top = get(0), right = get(1), bottom = get(2), left = get(3))

private fun String?.toArgb(): Long? = parseCssColor(this)

private val SIDES = listOf("top", "right", "bottom", "left")
private val FIT_CONTENT_WIDTHS = setOf("fit-content", "max-content", "min-content")
private val FIT_CONTENT_DISPLAYS = setOf("inline-block", "inline-flex", "inline-grid", "table", "inline-table")

private const val THIN_BORDER_DP = 1f
private const val MEDIUM_BORDER_DP = 3f
private const val THICK_BORDER_DP = 5f
private const val MIN_BORDER_DP = 0.5f
private const val MAX_BORDER_DP = 8f
private const val MAX_RADIUS_DP = 200f
private const val MIN_MARKER_ROOM_EM = 1.25f
private const val MIN_WIDTH_EM = 1f
private const val MAX_WIDTH_EM = 200f
private const val MIN_FRACTION = 0.05f
private const val MAX_SHADOWS = 4
