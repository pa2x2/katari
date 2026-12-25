package app.katari.entry.interactions.book.document.reader

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.reader.box.bookDocumentBoxes
import app.katari.entry.interactions.book.document.reader.box.hangingRoomEm
import app.katari.entry.interactions.book.document.reader.box.textBackdrop
import app.katari.entry.interactions.book.document.reader.floats.BookDocumentFloatWrap
import app.katari.entry.interactions.book.document.reader.floats.bookDocumentFloatSlot
import app.katari.entry.interactions.book.document.reader.floats.splitAtFloat
import app.katari.entry.interactions.book.document.reader.floats.wrapsAroundFloat
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentAuthoredStyling
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentTextBackdrop
import app.katari.entry.interactions.book.document.reader.transition.BookDocumentChapterTransition
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentSingleTitleEnd
import app.katari.entry.interactions.viewer.EntryChildDirection
import app.katari.presentation.kit.content.ReadingMetrics
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.domain.entry.model.EntryChapter

/** Renders one stable-key row without invalidating unchanged prose when the chapter window moves. */
@Composable
internal fun BookDocumentViewerRow(
    item: BookDocumentViewerItem<EntryChapter>,
    transitionDirection: EntryChildDirection?,
    loadState: BookDocumentChapterLoadState?,
    onAnchorClick: (BookDocumentSection<EntryChapter>, BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    onTransitionRetry: (EntryChapter) -> Unit,
    transitionVerticalPadding: Dp = ReadingMetrics.chapterBoundaryGap,
    startsPage: Boolean = false,
    endsPage: Boolean = false,
    continuesFromPreviousPage: Boolean = false,
    continuesOnNextPage: Boolean = false,
    wrapFloats: Boolean = false,
) {
    when (item) {
        is BookDocumentViewerItem.Block -> {
            val selection = LocalBookDocumentChapterSelection.current
            if (selection?.allowsSelection(item.section.owner.id) != false) {
                BookDocumentViewerBlock(
                    item = item,
                    onAnchorClick = onAnchorClick,
                    onExternalLinkClick = onExternalLinkClick,
                    startsPage = startsPage,
                    endsPage = endsPage,
                    continuesFromPreviousPage = continuesFromPreviousPage,
                    continuesOnNextPage = continuesOnNextPage,
                    wrapFloats = wrapFloats,
                )
            } else {
                DisableSelection {
                    BookDocumentViewerBlock(
                        item = item,
                        onAnchorClick = onAnchorClick,
                        onExternalLinkClick = onExternalLinkClick,
                        startsPage = startsPage,
                        endsPage = endsPage,
                        continuesFromPreviousPage = continuesFromPreviousPage,
                        continuesOnNextPage = continuesOnNextPage,
                        wrapFloats = wrapFloats,
                    )
                }
            }
        }
        is BookDocumentViewerItem.Transition -> DisableSelection {
            val singleTitleEnd = LocalBookDocumentSingleTitleEnd.current
            val direction = transitionDirection ?: item.transition.direction
            val boundary = Modifier
                .fillMaxWidth()
                .padding(horizontal = KatariTheme.spacing.xl, vertical = transitionVerticalPadding)
            when {
                singleTitleEnd == null ->
                    BookDocumentChapterTransition(
                        transition = item.transition,
                        direction = direction,
                        loadState = loadState,
                        onRetry = item.transition.to?.let { chapter -> { onTransitionRetry(chapter) } },
                        modifier = boundary,
                    )
                direction == EntryChildDirection.NEXT -> singleTitleEnd(boundary)
                else -> Spacer(boundary)
            }
        }
    }
}

/**
 * [wrapFloats] lets text wrap around a floated block before it. Only the scrolling reader does: a page break would
 * have to fall inside the float's height, and pages measure blocks one at a time, so paged modes stack floats.
 * [startsPage] and [endsPage] say the block is at a page's top or bottom, where its margin is left out.
 */
@Composable
internal fun BookDocumentViewerBlock(
    item: BookDocumentViewerItem.Block<EntryChapter>,
    onAnchorClick: (BookDocumentSection<EntryChapter>, BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    startsPage: Boolean = false,
    endsPage: Boolean = false,
    continuesFromPreviousPage: Boolean = false,
    continuesOnNextPage: Boolean = false,
    wrapFloats: Boolean = false,
) {
    val styling = LocalBookDocumentAuthoredStyling.current
    val typography = LocalBookDocumentTypography.current.forChapter(item.section)
    val textScale = typography.textScale
    val blocks = item.section.document.blocks
    val blockIndex = item.section.viewerBlockIndex(item.content.id)
    val wrappedFloat = blocks.getOrNull(blockIndex - 1)
        ?.takeIf { wrapFloats && it.style.flow.float != null && item.content.wrapsAroundFloat() }
    // A float is drawn by the text it wraps into.
    if (wrapFloats && item.content.style.flow.float != null &&
        blocks.getOrNull(blockIndex + 1)?.wrapsAroundFloat() == true
    ) {
        return
    }
    val slices =
        remember(item.section, item.content.id, styling.enabled, continuesFromPreviousPage, continuesOnNextPage) {
            if (styling.enabled) {
                item.section.boxIndex.slices(
                    blockIndex = item.section.viewerBlockIndex(item.content.id),
                    startsBlock = !continuesFromPreviousPage,
                    endsBlock = !continuesOnNextPage,
                )
            } else {
                emptyList()
            }
        }
    val outerSurface = LocalBookDocumentTextBackdrop.current
    CompositionLocalProvider(
        LocalLayoutDirection provides BOOK_DOCUMENT_LAYOUT_DIRECTION,
        LocalBookDocumentTypography provides typography,
        LocalBookDocumentSectionKey provides item.section.key,
        LocalBookDocumentResourceLoader provides item.section.resourceLoader,
        LocalBookDocumentSelectionChapterId provides item.section.owner.id,
        LocalBookDocumentTextBackdrop provides slices.textBackdrop(styling, outerSurface),
    ) {
        // A wrapped float is drawn beside this block, so the block before the float is the one above it.
        val spacing = typography.blockSpacing(
            block = item.content,
            previous = blocks.getOrNull(if (wrappedFloat != null) blockIndex - 2 else blockIndex - 1),
            cutAbove = startsPage || continuesFromPreviousPage,
            cutBelow = endsPage || continuesOnNextPage,
        )
        val emDp = BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * textScale
        // A float that does not wrap stacks above the text in its own slot, inside the boxes it shares.
        val stackedFloat = item.content.style.flow.float
        val (outerSlices, floatSlices) = if (stackedFloat != null) {
            slices.splitAtFloat(item.section.boxIndex.ownBoxCount(blockIndex))
        } else {
            slices to emptyList()
        }
        // Boxes nest, so the ones that close here are the innermost.
        val continuingSlices = outerSlices.takeWhile { !it.closes }
        val closingSlices = outerSlices.drop(continuingSlices.size)
        val shrinkable = wrappedFloat == null && stackedFloat == null &&
            item.content.content is BookDocumentBlockContent.Text
        // Boxes sit inside the page inset and around the gap, so a box's slices meet without a seam.
        val modifier = Modifier
            .fillMaxWidth()
            .padding(start = typography.blockInset, end = typography.blockInset)
            .bookDocumentBoxes(continuingSlices, styling, emDp, outerSurface, shrinkable)
            .bookDocumentBoxes(
                closingSlices,
                styling,
                emDp,
                continuingSlices.textBackdrop(styling, outerSurface),
                shrinkable,
            )
            .then(
                if (stackedFloat != null) {
                    Modifier.bookDocumentFloatSlot(stackedFloat, emDp)
                        .bookDocumentBoxes(floatSlices, styling, emDp, outerSlices.textBackdrop(styling, outerSurface))
                } else {
                    Modifier
                },
            )
        if (wrappedFloat != null) {
            BookDocumentFloatWrap(
                float = wrappedFloat,
                // Only boxes of the float alone go with it; boxes it shares with the text are drawn by the row.
                floatSlices = if (styling.enabled) {
                    item.section.boxIndex.slices(blockIndex - 1)
                        .splitAtFloat(item.section.boxIndex.ownBoxCount(blockIndex - 1)).second
                } else {
                    emptyList()
                },
                text = item.content,
                owningContent = item.section.document.document.content,
                sectionKey = item.section.key,
                resourceLoader = item.section.resourceLoader,
                onAnchorClick = { target -> onAnchorClick(item.section, target) },
                onExternalLinkClick = onExternalLinkClick,
                spacing = spacing,
                modifier = modifier,
            )
        } else {
            BookDocumentBlockRenderer(
                block = item.content,
                owningContent = item.section.document.document.content,
                sectionKey = item.section.key,
                resourceLoader = item.section.resourceLoader,
                onAnchorClick = { target -> onAnchorClick(item.section, target) },
                onExternalLinkClick = onExternalLinkClick,
                spacing = spacing,
                continuesParagraph = continuesFromPreviousPage,
                continuedAfter = continuesOnNextPage,
                hangingRoomEm = slices.hangingRoomEm(item.content),
                modifier = modifier,
            )
        }
    }
}
