package app.katari.entry.interactions.book.document.reader

import androidx.compose.ui.unit.LayoutDirection

/**
 * The direction a book's content is laid out and measured in, whatever the app's own. A document keeps its stylesheet's
 * sides as written, left and right margins, borders and floats, and takes inline-start and inline-end as left and right,
 * so rows, boxes and tables run left to right to put each side where the book does. Each paragraph's text still runs in
 * the direction it declares or starts with.
 */
internal val BOOK_DOCUMENT_LAYOUT_DIRECTION = LayoutDirection.Ltr
