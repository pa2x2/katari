package app.katari.entry.interactions.book.document.reader.box

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import app.katari.entry.interactions.book.document.model.BookDocumentBorder
import app.katari.entry.interactions.book.document.model.BookDocumentBorderStyle
import app.katari.entry.interactions.book.document.model.BookDocumentBoxPosition
import app.katari.entry.interactions.book.document.model.BookDocumentBoxStyle
import app.katari.entry.interactions.book.document.model.BookDocumentGradient
import app.katari.entry.interactions.book.document.reader.theme.BookDocumentAuthoredStyling
import app.katari.presentation.kit.content.DocumentBorder
import app.katari.presentation.kit.content.DocumentBorderStyle
import app.katari.presentation.kit.content.DocumentBorders
import app.katari.presentation.kit.content.DocumentBoxDecoration
import app.katari.presentation.kit.content.DocumentCorners
import app.katari.presentation.kit.content.DocumentGradient
import app.katari.presentation.kit.content.DocumentShadow
import app.katari.presentation.kit.content.ReadingMetrics
import app.katari.presentation.kit.content.documentBox

/**
 * Lays out and draws [slices], outermost first, around a block's content, on [surface], the surface around the
 * outermost one. A box can shrink to its content only when [shrinkable]: shrinking asks the content its intrinsic
 * width, which images, tables and rows can't answer.
 */
internal fun Modifier.bookDocumentBoxes(
    slices: List<BookDocumentBoxSlice>,
    styling: BookDocumentAuthoredStyling,
    emDp: Float,
    surface: Color,
    shrinkable: Boolean = false,
): Modifier = slices.fold(this to surface) { (modifier, around), slice ->
    modifier.boxSlice(slice, styling, emDp, shrinkable, around) to slice.style.surface(styling).takeOrElse { around }
}.first

/** The surface a block's text is drawn on inside [this], the slices around it, which sit on [outer]. */
internal fun List<BookDocumentBoxSlice>.textBackdrop(styling: BookDocumentAuthoredStyling, outer: Color): Color =
    fold(outer) { around, slice -> slice.style.surface(styling).takeOrElse { around } }

// A gradient's first stop stands for the whole gradient when deciding what text on it needs.
private fun BookDocumentBoxStyle.surface(styling: BookDocumentAuthoredStyling): Color =
    styling.surface(backgroundArgb).takeOrElse { styling.surface(backgroundGradient?.stops?.first()?.colorArgb) }

private fun Modifier.boxSlice(
    slice: BookDocumentBoxSlice,
    styling: BookDocumentAuthoredStyling,
    emDp: Float,
    shrinkable: Boolean,
    surface: Color,
): Modifier {
    val frame = slice.frame(emDp)
    val decorated = if (slice.style.decorated) {
        Modifier.documentBox(slice.style.decoration(styling, surface), !slice.opens, !slice.closes)
    } else if (slice.style.hasQuoteRule) {
        Modifier.quoteRule(styling.palette.outline)
    } else {
        Modifier
    }
    return boxMargins(slice, emDp)
        .boxWidth(slice.style, emDp, fitContent = shrinkable && slice.style.fitContent && slice.opens && slice.closes)
        .then(decorated)
        .padding(frame.left, frame.top, frame.right, frame.bottom)
}

private fun Modifier.quoteRule(color: Color): Modifier =
    drawBehind { drawRect(color, size = size.copy(width = ReadingMetrics.quoteRuleWidth.toPx())) }

/** Draws [style]'s decoration over the whole node, on [surface], for a box whose layout its owner does itself. */
internal fun Modifier.bookDocumentBoxDecoration(
    style: BookDocumentBoxStyle,
    styling: BookDocumentAuthoredStyling,
    surface: Color,
): Modifier =
    if (style.decorated) {
        documentBox(
            style.decoration(styling, surface),
            continuesAbove = false,
            continuesBelow = false,
        )
    } else {
        this
    }

// Margins given as a fraction of the row wait for its width, which padding doesn't know.
private fun Modifier.boxMargins(slice: BookDocumentBoxSlice, emDp: Float): Modifier {
    if (slice.style.leftMarginFraction == 0f && slice.style.rightMarginFraction == 0f) {
        val margins = slice.margins(emDp)
        return padding(margins.left, margins.top, margins.right, margins.bottom)
    }
    return layout { measurable, constraints ->
        val available = if (constraints.hasBoundedWidth) constraints.maxWidth.toDp() else 0.dp
        val margins = slice.margins(emDp, available)
        val left = margins.left.roundToPx()
        val top = margins.top.roundToPx()
        val horizontal = left + margins.right.roundToPx()
        val vertical = top + margins.bottom.roundToPx()
        val placeable = measurable.measure(constraints.offset(-horizontal, -vertical))
        layout(placeable.width + horizontal, placeable.height + vertical) { placeable.placeRelative(left, top) }
    }
}

// Shrinking to the content only works for a box of one slice; the slices of a longer box would each get their own width.
private fun Modifier.boxWidth(style: BookDocumentBoxStyle, emDp: Float, fitContent: Boolean): Modifier {
    if (style.maxWidthEm == null && style.widthFraction == null && !fitContent) return this
    return layout { measurable, constraints ->
        if (!constraints.hasBoundedWidth) {
            val placeable = measurable.measure(constraints)
            return@layout layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
        }
        val available = constraints.maxWidth
        var width = style.widthPx(available, emDp.dp.toPx())
        if (fitContent) width = minOf(width, measurable.maxIntrinsicWidth(constraints.maxHeight))
        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        val left = when (style.position) {
            BookDocumentBoxPosition.START -> 0
            BookDocumentBoxPosition.CENTER -> (available - width) / 2
            BookDocumentBoxPosition.END -> available - width
        }
        layout(available, placeable.height) { placeable.placeRelative(left, 0) }
    }
}

/**
 * A box that paints its own background is a surface of the book, so its border and shadows, which edge that surface,
 * are drawn as written with it. A box without one draws them on the [surface] behind it.
 */
private fun BookDocumentBoxStyle.decoration(
    styling: BookDocumentAuthoredStyling,
    surface: Color,
): DocumentBoxDecoration {
    val ownSurface = surface(styling)
    val filled = ownSurface.isSpecified
    val lineColor = styling.inheritedText(styling.palette.foreground, ownSurface.takeOrElse { surface })
    val borderColor = { argb: Long -> if (filled) styling.surface(argb) else styling.line(argb, surface) }
    val boxShadowColor = { argb: Long -> if (filled) styling.surface(argb) else styling.shadowColor(argb, surface) }
    return DocumentBoxDecoration(
        background = styling.surface(backgroundArgb),
        gradient = backgroundGradient?.let { gradient ->
            DocumentGradient(
                radial = gradient.kind == BookDocumentGradient.Kind.RADIAL,
                angleDegrees = gradient.angleDegrees,
                stops = gradient.stops.map { stop -> styling.surface(stop.colorArgb) to stop.position },
                repeating = gradient.repeating,
            )
        },
        borders = DocumentBorders(
            top = borders.top?.toKit(borderColor, lineColor),
            right = borders.right?.toKit(borderColor, lineColor),
            bottom = borders.bottom?.toKit(borderColor, lineColor),
            left = borders.left?.toKit(borderColor, lineColor),
        ),
        corners = with(cornerRadiiDp) { DocumentCorners(topLeft.dp, topRight.dp, bottomRight.dp, bottomLeft.dp) },
        shadows = shadows.map { shadow ->
            DocumentShadow(
                offsetX = shadow.offsetXDp.dp,
                offsetY = shadow.offsetYDp.dp,
                blur = shadow.blurDp.dp,
                spread = shadow.spreadDp.dp,
                color = shadow.colorArgb?.let(boxShadowColor) ?: lineColor,
                inset = shadow.inset,
            )
        },
    )
}

// A border without a colour takes the text colour, as CSS's currentcolor does.
private fun BookDocumentBorder.toKit(color: (Long) -> Color, textColor: Color) = DocumentBorder(
    width = widthDp.dp,
    color = colorArgb?.let(color) ?: textColor,
    style = when (style) {
        BookDocumentBorderStyle.SOLID -> DocumentBorderStyle.Solid
        BookDocumentBorderStyle.DASHED -> DocumentBorderStyle.Dashed
        BookDocumentBorderStyle.DOTTED -> DocumentBorderStyle.Dotted
        BookDocumentBorderStyle.DOUBLE -> DocumentBorderStyle.Double
        BookDocumentBorderStyle.GROOVE -> DocumentBorderStyle.Groove
        BookDocumentBorderStyle.RIDGE -> DocumentBorderStyle.Ridge
        BookDocumentBorderStyle.INSET -> DocumentBorderStyle.Inset
        BookDocumentBorderStyle.OUTSET -> DocumentBorderStyle.Outset
    },
)
