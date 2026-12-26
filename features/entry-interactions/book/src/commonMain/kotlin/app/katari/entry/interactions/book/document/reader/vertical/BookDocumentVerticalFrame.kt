package app.katari.entry.interactions.book.document.reader.vertical

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import app.katari.entry.interactions.book.document.reader.BookDocumentTypography
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerItem
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentTypography
import app.katari.entry.interactions.book.document.reader.paging.takesPageOfItsOwn

/**
 * Lays its content out with width and height swapped and turns it a quarter turn, clockwise or back. Vertical text is
 * laid out as ordinary lines in a frame turned clockwise: its first line becomes the rightmost column, later lines
 * follow to the left, and a line's start is the column's top, so the reader's paging, positions, selection and search
 * keep working on the lines' own geometry. Inside that frame, a part that must stand upright, such as a picture, turns
 * back. Touches and clicks reach the content through the turn. Where the height is unbounded, as for a row of a
 * scrolling list, [unboundedLength] gives the length the turned content may take instead, such as the list's own.
 */
internal fun Modifier.quarterTurned(
    clockwise: Boolean,
    unboundedLength: () -> Int = { Constraints.Infinity },
): Modifier =
    layout { measurable, constraints ->
        val length = if (constraints.hasBoundedHeight) constraints.maxHeight else unboundedLength()
        val placeable = measurable.measure(
            Constraints(
                minWidth = constraints.minHeight.coerceAtMost(length),
                maxWidth = length,
                minHeight = constraints.minWidth,
                maxHeight = constraints.maxWidth,
            ),
        )
        val width = placeable.height.coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = placeable.width.coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            // Turned about its middle, the content lands in this box once their middles meet
            placeable.placeWithLayer(x = (width - placeable.width) / 2, y = (height - placeable.height) / 2) {
                rotationZ = if (clockwise) QUARTER_TURN else -QUARTER_TURN
            }
        }
    }

/**
 * [content] set as the reader sets the open book's text: in a frame turned clockwise with its upright characters stood
 * up when the text runs in vertical columns, or as it is otherwise.
 */
@Composable
internal fun BookDocumentTextFrame(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val glyphs = LocalBookDocumentVerticalText.current
    if (glyphs == null) {
        Box(modifier) { content() }
    } else {
        Box(modifier.quarterTurned(clockwise = true)) {
            CompositionLocalProvider(LocalBookDocumentUprightGlyphs provides glyphs, content = content)
        }
    }
}

/**
 * Whether [item] stands upright in vertical text rather than turning with it: a chapter transition, whose buttons and
 * words are the app's, or a block such as a picture or a table, which takes a page of its own there even once its
 * height is known.
 */
internal fun BookDocumentViewerItem<*>.standsUprightInVerticalText(): Boolean =
    this is BookDocumentViewerItem.Transition || (this is BookDocumentViewerItem.Block && takesPageOfItsOwn { false })

/**
 * How the reader sets the open book's text in vertical columns, null while it sets it in horizontal lines: the
 * [BookDocumentUprightGlyphs] every vertical frame of the reader shares.
 */
internal val LocalBookDocumentVerticalText = staticCompositionLocalOf<BookDocumentUprightGlyphs?> { null }

/**
 * Longest a line of the book's text grows: a comfortable line of body text on a wide window
 * ([BookDocumentTypography.columnWidth]), while a vertical column runs the page's whole height, since a page holds
 * many of them side by side.
 */
@Composable
internal fun bookDocumentLineLength(): Dp = if (LocalBookDocumentVerticalText.current != null) {
    Dp.Infinity
} else {
    LocalBookDocumentTypography.current.columnWidth(LocalDensity.current)
}
