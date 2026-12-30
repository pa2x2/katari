package app.katari.entry.interactions.book.document.reader.floats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentContent
import app.katari.entry.interactions.book.document.model.BookDocumentFloat
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.reader.BOOK_DOCUMENT_BASE_TEXT_SIZE_SP
import app.katari.entry.interactions.book.document.reader.BookDocumentBlockRenderer
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentTypography
import app.katari.entry.interactions.book.document.reader.box.BookDocumentBlockPlacement
import app.katari.entry.interactions.book.document.reader.box.BookDocumentBlockSpacing
import app.katari.entry.interactions.book.document.reader.box.BookDocumentBoxIndex
import app.katari.entry.interactions.book.document.reader.box.bookDocumentBoxes
import app.katari.entry.interactions.book.document.reader.box.textBackdrop
import app.katari.entry.interactions.book.document.reader.measureBookDocumentText
import app.katari.entry.interactions.book.document.reader.paging.pageTextSlice
import app.katari.entry.interactions.book.document.reader.rememberBookDocumentFonts
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentAuthoredStyling
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentTextBackdrop
import app.katari.entry.interactions.book.preparation.BookPublicationResourceLoader
import app.katari.presentation.kit.theme.KatariTheme

/**
 * Whether the block at [index] is text that wraps around the float before it. It doesn't where a box ends between the
 * two, since the text's row draws the float and would leave the box open.
 */
internal fun BookDocumentBoxIndex.wrapsAroundFloatBefore(index: Int): Boolean {
    val text = blocks.getOrNull(index)?.takeIf { it.content is BookDocumentBlockContent.Text } ?: return false
    return blocks.getOrNull(index - 1)?.style?.flow?.float != null && !text.style.flow.clearsFloats &&
        boxesAround(index - 1).none { it.firstBlockIndex < index - 1 && it.lastBlockIndex == index - 1 }
}

/**
 * Draws a floated block, inside the boxes of [floatPlacement] that are its alone, beside the start of the text block
 * after it, which keeps [spacing] above and below it. The
 * text is measured at the width left beside the float and split at the first line below it, so the rest runs at full
 * width; the split is a text offset, so both parts keep the block's reading positions.
 */
@Composable
internal fun BookDocumentFloatWrap(
    float: BookDocumentBlock,
    floatPlacement: BookDocumentBlockPlacement,
    text: BookDocumentBlock,
    owningContent: BookDocumentContent,
    sectionKey: String,
    resourceLoader: BookPublicationResourceLoader?,
    onAnchorClick: (BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    spacing: BookDocumentBlockSpacing,
    modifier: Modifier = Modifier,
) {
    val spec = checkNotNull(float.style.flow.float)
    val styling = LocalBookDocumentAuthoredStyling.current
    val surface = LocalBookDocumentTextBackdrop.current
    val typography = LocalBookDocumentTypography.current
    val emDp = BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * typography.textScale
    val fonts = rememberBookDocumentFonts(text)
    val textMeasurer = rememberTextMeasurer(cacheSize = 0)
    val gap = KatariTheme.spacing.m

    @Composable
    fun Part(
        block: BookDocumentBlock,
        identity: String,
        partSpacing: BookDocumentBlockSpacing,
        continuesParagraph: Boolean,
        continuedAfter: Boolean,
    ) = BookDocumentBlockRenderer(
        block = block,
        owningContent = owningContent,
        sectionKey = sectionKey,
        resourceLoader = resourceLoader,
        onAnchorClick = onAnchorClick,
        onExternalLinkClick = onExternalLinkClick,
        spacing = partSpacing,
        selectionIdentity = identity,
        continuesParagraph = continuesParagraph,
        continuedAfter = continuedAfter,
    )

    SubcomposeLayout(modifier) { constraints ->
        val available = constraints.maxWidth
        val emPx = emDp.dp.toPx()
        val gapPx = gap.roundToPx()
        val floatWidth = spec.widthPx(available, emPx)
        val floatPlaceable = subcompose("float") {
            val floatSurface = floatPlacement.slices.textBackdrop(styling, surface)
            CompositionLocalProvider(LocalBookDocumentTextBackdrop provides floatSurface) {
                BookDocumentBlockRenderer(
                    block = float,
                    owningContent = owningContent,
                    sectionKey = sectionKey,
                    resourceLoader = resourceLoader,
                    onAnchorClick = onAnchorClick,
                    onExternalLinkClick = onExternalLinkClick,
                    spacing = floatPlacement.spacing,
                    modifier = Modifier.bookDocumentBoxes(floatPlacement.slices, styling, emDp, surface),
                )
            }
        }.single().measure(Constraints(minWidth = floatWidth, maxWidth = floatWidth))
        val besideWidth = (available - floatWidth - gapPx).coerceAtLeast(1)
        val source = owningContent.text
        val measured = textMeasurer.measureBookDocumentText(
            block = text,
            blockText = source.substring(text.logicalStart, text.logicalEndExclusive),
            fonts = fonts,
            typography = typography,
            width = besideWidth,
        )
        val spacingBefore = spacing.topEm * emPx
        val lines = measured.layout.lineCount
        val besideLines = (0 until lines).count { line ->
            measured.layout.getLineTop(line) + spacingBefore < floatPlaceable.height
        }
        val split = if (besideLines in 1 until lines) measured.sourceLineStart(besideLines) else null
        val (beside, below) = if (split != null && split in 1 until text.logicalLength) {
            text.pageTextSlice(source, 0, split) to text.pageTextSlice(source, split, text.logicalLength)
        } else {
            text to null
        }
        val besidePlaceable = subcompose("beside") {
            Part(
                beside,
                text.id.value,
                if (below == null) spacing else spacing.copy(bottomEm = 0f),
                continuesParagraph = false,
                continuedAfter = below != null,
            )
        }.single().measure(Constraints(minWidth = besideWidth, maxWidth = besideWidth))
        val belowPlaceable = below?.let { block ->
            subcompose("below") {
                Part(
                    block,
                    "${text.id.value}:below-float",
                    spacing.copy(topEm = 0f),
                    continuesParagraph = true,
                    continuedAfter = false,
                )
            }.single().measure(Constraints(minWidth = available, maxWidth = available))
        }
        val besideHeight = maxOf(floatPlaceable.height, besidePlaceable.height)
        layout(available, besideHeight + (belowPlaceable?.height ?: 0)) {
            val left = spec.side == BookDocumentFloat.Side.LEFT
            floatPlaceable.place(if (left) 0 else available - floatWidth, 0)
            besidePlaceable.place(if (left) floatWidth + gapPx else 0, 0)
            belowPlaceable?.place(0, besideHeight)
        }
    }
}
