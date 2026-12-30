package app.katari.entry.interactions.book.document.reader.list

import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentTextDirection
import app.katari.entry.interactions.book.document.reader.BOOK_DOCUMENT_BASE_TEXT_SIZE_SP
import app.katari.entry.interactions.book.document.reader.BookDocumentSelectableText
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentTypography

/**
 * Stands [marker], the bullet or number of the list item [block] begins, beside the first line of [content], in the
 * room the list's box keeps there. It takes no room itself, so the item's lines are as wide as without it.
 */
@Composable
internal fun BookDocumentListMarked(
    marker: String,
    block: BookDocumentBlock,
    selectionIdentity: String,
    content: @Composable () -> Unit,
) {
    val textScale = LocalBookDocumentTypography.current.textScale
    Layout(
        contents = listOf(
            {
                BookDocumentSelectableText(
                    text = marker,
                    links = emptyList(),
                    inlineStyles = emptyList(),
                    identity = "$selectionIdentity:list-marker",
                    block = block,
                    separatorAfter = " ",
                    onAnchorClick = {},
                    onExternalLinkClick = {},
                    // The indent of the paragraph beside it isn't the marker's
                    continuesParagraph = true,
                )
            },
            content,
        ),
    ) { (markers, contents), constraints ->
        val item = contents.single().measure(constraints)
        val mark = markers.single().measure(Constraints())
        val itemBaseline = item[FirstBaseline]
        val markBaseline = mark[FirstBaseline]
        val top = if (itemBaseline == AlignmentLine.Unspecified || markBaseline == AlignmentLine.Unspecified) {
            0
        } else {
            itemBaseline - markBaseline
        }
        val gap = (MARKER_GAP_EM * BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * textScale).sp.roundToPx()
        layout(item.width, item.height) {
            item.place(0, 0)
            val rightToLeft = block.style.direction == BookDocumentTextDirection.RIGHT_TO_LEFT
            mark.place(if (rightToLeft) item.width + gap else -gap - mark.width, top)
        }
    }
}

private const val MARKER_GAP_EM = 0.4f
