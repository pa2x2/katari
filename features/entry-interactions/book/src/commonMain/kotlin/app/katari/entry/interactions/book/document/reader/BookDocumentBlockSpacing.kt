package app.katari.entry.interactions.book.document.reader

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlock

/** The space kept above and below a block, in em of the reader's base text size. */
@Immutable
internal data class BookDocumentBlockSpacing(val topEm: Float, val bottomEm: Float) {
    fun top(textScale: Float): Dp = (topEm * BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * textScale).dp

    fun bottom(textScale: Float): Dp = (bottomEm * BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * textScale).dp

    companion object {
        val None = BookDocumentBlockSpacing(0f, 0f)
    }
}

/**
 * The space around [block], whatever draws or measures it, below [previous], the block drawn above it. Neighbouring
 * margins overlap as a browser's do: the gap between two blocks is the larger of the first's bottom margin and the
 * second's top margin, and since the first keeps its bottom margin, the second keeps only what its top margin adds.
 * [cutAbove] and [cutBelow] drop the margin at a page's edge, or where the block goes on from or onto another page.
 */
internal fun BookDocumentTypography.blockSpacing(
    block: BookDocumentBlock,
    previous: BookDocumentBlock?,
    cutAbove: Boolean = false,
    cutBelow: Boolean = false,
): BookDocumentBlockSpacing {
    val above = previous?.let(::spacingAfterEm) ?: 0f
    return BookDocumentBlockSpacing(
        topEm = if (cutAbove) 0f else (spacingBeforeEm(block) - above).coerceAtLeast(0f),
        bottomEm = if (cutBelow) 0f else spacingAfterEm(block),
    )
}
