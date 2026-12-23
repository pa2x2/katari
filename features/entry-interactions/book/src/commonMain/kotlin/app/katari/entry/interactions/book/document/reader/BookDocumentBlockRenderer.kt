package app.katari.entry.interactions.book.document.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentContent
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.reader.figure.BookDocumentFigureRenderer
import app.katari.entry.interactions.book.document.reader.hyphenation.breaksWordAt
import app.katari.entry.interactions.book.document.reader.sidebyside.BookDocumentSideBySideRenderer
import app.katari.entry.interactions.book.document.reader.table.BookDocumentTableRenderer
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentReaderPalette
import app.katari.entry.interactions.book.preparation.BookPublicationResourceLoader
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Projects and renders one composed semantic block, with [spacing] above and below it, without retaining chapter-wide
 * Android spans. [continuesParagraph] says a text block is the rest of a paragraph begun elsewhere, and [continuedAfter]
 * that the paragraph goes on past the block's end, on the next page or below a float. [hangingRoomEm] is the room the
 * boxes around the block leave beside it, for a text block's first line to be pulled back into.
 */
@Composable
internal fun BookDocumentBlockRenderer(
    block: BookDocumentBlock,
    owningContent: BookDocumentContent,
    sectionKey: String,
    resourceLoader: BookPublicationResourceLoader?,
    onAnchorClick: (BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    spacing: BookDocumentBlockSpacing,
    selectionIdentity: String = block.id.value,
    continuesParagraph: Boolean = false,
    continuedAfter: Boolean = false,
    hangingRoomEm: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBookDocumentReaderPalette.current
    val typography = LocalBookDocumentTypography.current
    val textScale = typography.textScale
    val blockText = remember(block, owningContent.text) {
        owningContent.text.substring(block.logicalStart, block.logicalEndExclusive)
    }
    Column(
        modifier = modifier.padding(top = spacing.top(textScale), bottom = spacing.bottom(textScale)),
    ) {
        when (val content = block.content) {
            is BookDocumentBlockContent.Text -> BookDocumentSelectableText(
                text = blockText,
                links = block.links,
                inlineStyles = block.inlineStyles,
                identity = selectionIdentity,
                block = block,
                separatorAfter = "\n\n",
                onAnchorClick = onAnchorClick,
                onExternalLinkClick = onExternalLinkClick,
                canonicalStart = 0,
                continuesParagraph = continuesParagraph,
                endsInsideWord = continuedAfter && typography.hyphenates(block) &&
                    breaksWordAt(owningContent.text, block.logicalEndExclusive),
                hangingRoomEm = hangingRoomEm,
            )
            is BookDocumentBlockContent.ListBlock -> Column(
                verticalArrangement = Arrangement.spacedBy((4 * textScale).dp),
            ) {
                content.items.forEachIndexed { index, item ->
                    Row(modifier = Modifier.padding(start = (item.depth * 18 * textScale).dp)) {
                        BookDocumentSelectableText(
                            text = item.marker ?: if (content.ordered) "${content.start + index}." else "•",
                            links = emptyList(),
                            inlineStyles = emptyList(),
                            identity = "$selectionIdentity:list-marker:$index",
                            block = block,
                            leadingSelectionText = "  ".repeat(item.depth),
                            separatorAfter = " ",
                            onAnchorClick = onAnchorClick,
                            onExternalLinkClick = onExternalLinkClick,
                            modifier = Modifier.width((32 * textScale).dp),
                        )
                        BookDocumentRichTextRenderer(
                            value = item.content,
                            identity = "$selectionIdentity:list:$index",
                            block = block,
                            onAnchorClick = onAnchorClick,
                            onExternalLinkClick = onExternalLinkClick,
                            separatorAfter = if (index == content.items.lastIndex) "\n\n" else "\n",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            is BookDocumentBlockContent.Figure -> BookDocumentFigureRenderer(
                content = content,
                block = block,
                selectionIdentity = selectionIdentity,
                resourceLoader = resourceLoader,
                onAnchorClick = onAnchorClick,
                onExternalLinkClick = onExternalLinkClick,
            )
            is BookDocumentBlockContent.Table -> BookDocumentTableRenderer(
                content = content,
                block = block,
                selectionIdentity = selectionIdentity,
                onAnchorClick = onAnchorClick,
                onExternalLinkClick = onExternalLinkClick,
            )
            is BookDocumentBlockContent.Disclosure -> BookDocumentDisclosureRenderer(
                content = content,
                block = block,
                selectionIdentity = selectionIdentity,
                sectionKey = sectionKey,
                resourceLoader = resourceLoader,
                onAnchorClick = onAnchorClick,
                onExternalLinkClick = onExternalLinkClick,
            )
            is BookDocumentBlockContent.SideBySide -> BookDocumentSideBySideRenderer(
                content = content,
                block = block,
                selectionIdentity = selectionIdentity,
                sectionKey = sectionKey,
                resourceLoader = resourceLoader,
                onAnchorClick = onAnchorClick,
                onExternalLinkClick = onExternalLinkClick,
            )
            BookDocumentBlockContent.ThematicBreak -> Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(KatariTheme.sizes.border)
                    .background(palette.outline),
            )
            is BookDocumentBlockContent.Unsupported -> BookDocumentSelectableText(
                text = stringResource(MR.strings.book_document_unsupported, content.elementType),
                links = emptyList(),
                inlineStyles = emptyList(),
                identity = "$selectionIdentity:unsupported",
                block = block,
                separatorAfter = "\n\n",
                onAnchorClick = onAnchorClick,
                onExternalLinkClick = onExternalLinkClick,
                standIn = true,
            )
        }
    }
}
