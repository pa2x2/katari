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
import app.katari.entry.interactions.book.document.reader.box.placement
import app.katari.entry.interactions.book.document.reader.box.textBackdrop
import app.katari.entry.interactions.book.document.reader.floats.BookDocumentFloatWrap
import app.katari.entry.interactions.book.document.reader.floats.bookDocumentFloatSlot
import app.katari.entry.interactions.book.document.reader.floats.splitAtFloat
import app.katari.entry.interactions.book.document.reader.floats.wrapsAroundFloatBefore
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
    val boxes = item.section.boxIndex
    val blockIndex = item.section.viewerBlockIndex(item.content.id)
    // A float is drawn by the text it wraps into.
    if (wrapFloats && boxes.wrapsAroundFloatBefore(blockIndex + 1)) return
    val wrappedFloatIndex = (blockIndex - 1).takeIf { wrapFloats && boxes.wrapsAroundFloatBefore(blockIndex) }
    val placement = remember(
        boxes,
        blockIndex,
        typography,
        styling.enabled,
        wrappedFloatIndex,
        startsPage,
        endsPage,
        continuesFromPreviousPage,
        continuesOnNextPage,
    ) {
        typography.placement(
            boxes = boxes,
            index = blockIndex,
            styled = styling.enabled,
            rowStart = wrappedFloatIndex ?: blockIndex,
            startsBlock = !continuesFromPreviousPage,
            endsBlock = !continuesOnNextPage,
            cutAbove = startsPage,
            cutBelow = endsPage,
        )
    }
    val slices = placement.slices
    val outerSurface = LocalBookDocumentTextBackdrop.current
    CompositionLocalProvider(
        LocalLayoutDirection provides BOOK_DOCUMENT_LAYOUT_DIRECTION,
        LocalBookDocumentTypography provides typography,
        LocalBookDocumentSectionKey provides item.section.key,
        LocalBookDocumentResourceLoader provides item.section.resourceLoader,
        LocalBookDocumentSelectionChapterId provides item.section.owner.id,
        LocalBookDocumentTextBackdrop provides slices.textBackdrop(styling, outerSurface),
    ) {
        val emDp = BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * textScale
        // A float that does not wrap stacks above the text in its own slot, inside the boxes it shares.
        val stackedFloat = item.content.style.flow.float
        val (outerSlices, floatSlices) = if (stackedFloat != null) {
            slices.splitAtFloat(boxes.ownBoxCount(blockIndex))
        } else {
            slices to emptyList()
        }
        val shrinkable = wrappedFloatIndex == null && stackedFloat == null &&
            item.content.content is BookDocumentBlockContent.Text
        // Boxes sit inside the page inset and around the gap, so a box's slices meet without a seam.
        val modifier = Modifier
            .fillMaxWidth()
            .padding(start = typography.blockInset, end = typography.blockInset)
            .bookDocumentBoxes(outerSlices, styling, emDp, outerSurface, shrinkable)
            .then(
                if (stackedFloat != null) {
                    Modifier.bookDocumentFloatSlot(stackedFloat, emDp)
                        .bookDocumentBoxes(floatSlices, styling, emDp, outerSlices.textBackdrop(styling, outerSurface))
                } else {
                    Modifier
                },
            )
        if (wrappedFloatIndex != null) {
            val floatPlacement = remember(boxes, wrappedFloatIndex, typography, styling.enabled) {
                val whole = typography.placement(boxes, wrappedFloatIndex, styling.enabled)
                // The boxes it shares with the text are drawn by the row
                whole.copy(slices = whole.slices.splitAtFloat(boxes.ownBoxCount(wrappedFloatIndex)).second)
            }
            BookDocumentFloatWrap(
                float = boxes.blocks[wrappedFloatIndex],
                floatPlacement = floatPlacement,
                text = item.content,
                owningContent = item.section.document.document.content,
                sectionKey = item.section.key,
                resourceLoader = item.section.resourceLoader,
                onAnchorClick = { target -> onAnchorClick(item.section, target) },
                onExternalLinkClick = onExternalLinkClick,
                spacing = placement.spacing,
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
                spacing = placement.spacing,
                continuesParagraph = continuesFromPreviousPage,
                continuedAfter = continuesOnNextPage,
                hangingRoomEm = slices.hangingRoomEm(item.content),
                modifier = modifier,
            )
        }
    }
}
