package app.katari.entry.interactions.book.document.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onLayoutRectChanged
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentInlineStyleRange
import app.katari.entry.interactions.book.document.model.BookDocumentLink
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.reader.hyphenation.LAYOUT_SHOWS_SOFT_HYPHENS
import app.katari.entry.interactions.book.document.reader.hyphenation.hyphenMarks
import app.katari.entry.interactions.book.document.reader.input.secondaryClicks
import app.katari.entry.interactions.book.document.reader.links.BookDocumentLinkMenu
import app.katari.entry.interactions.book.document.reader.links.webLinkAt
import app.katari.entry.interactions.book.document.reader.position.BookDocumentViewportText
import app.katari.entry.interactions.book.document.reader.position.LocalBookDocumentViewportGeometry
import app.katari.entry.interactions.book.document.reader.readings.hasReadingMarks
import app.katari.entry.interactions.book.document.reader.readings.readingMarks
import app.katari.entry.interactions.book.document.reader.search.LocalBookDocumentContentStart
import app.katari.entry.interactions.book.document.reader.search.LocalBookDocumentMatchClearance
import app.katari.entry.interactions.book.document.reader.search.LocalBookDocumentSearchMarks
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentAuthoredStyling
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentReaderPalette
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentTextBackdrop
import app.katari.entry.interactions.book.document.reader.vertical.LocalBookDocumentUprightGlyphs
import app.katari.entry.interactions.book.document.reader.vertical.uprightGlyphs
import app.katari.presentation.kit.content.ReadingMetrics
import app.katari.presentation.kit.theme.KatariTheme

/**
 * Compose text leaf that keeps document semantics available to the chapter selection owner. [standIn] marks text that
 * replaces missing content, such as an unsupported element's notice, and draws it in the page's stand-in colour.
 * [canonicalStart] is where [text] starts within [block]'s canonical text, which places search marks on it; null for
 * text the document doesn't contain, such as a list marker or a notice. [endsInsideWord] says the paragraph goes on
 * elsewhere from inside the word [text] ends with, so its last line ends with a hyphen. [hangingRoomEm] is the room
 * beside [text] that a first line the book pulls back may use.
 */
@Composable
internal fun BookDocumentSelectableText(
    text: String,
    links: List<BookDocumentLink>,
    inlineStyles: List<BookDocumentInlineStyleRange>,
    identity: String,
    block: BookDocumentBlock,
    separatorAfter: String,
    onAnchorClick: (BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    leadingSelectionText: String = "",
    baseFontSizeSp: Float = BOOK_DOCUMENT_BASE_TEXT_SIZE_SP,
    standIn: Boolean = false,
    canonicalStart: Int? = null,
    continuesParagraph: Boolean = false,
    endsInsideWord: Boolean = false,
    hangingRoomEm: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val fonts = rememberBookDocumentFonts(block.style.fontFamily, inlineStyles)
    val palette = LocalBookDocumentReaderPalette.current
    val typography = LocalBookDocumentTypography.current
    val textScale = typography.textScale
    val selection = LocalBookDocumentChapterSelection.current
    val chapterId = requireNotNull(LocalBookDocumentSelectionChapterId.current) {
        "Selectable book text must belong to a chapter"
    }
    val sectionKey = LocalBookDocumentSectionKey.current.orEmpty()
    val terminalLineBreaks = text.length - text.trimEnd('\n').length
    val visibleText = text.dropLast(terminalLineBreaks)
    val transform = block.style.textTransform
    val wordSpace = typography.wordSpace(block)
    val hyphenates = typography.hyphenates(block)
    val readings = typography.readings
    val presentation =
        remember(visibleText, inlineStyles, transform, wordSpace, hyphenates, block.style.languageTag, readings) {
            val softHyphens = typography.softHyphens(block, visibleText)
            bookDocumentTextPresentation(visibleText, inlineStyles, transform, wordSpace, softHyphens, readings)
        }
    val styling = LocalBookDocumentAuthoredStyling.current
    val backdrop = LocalBookDocumentTextBackdrop.current
    val density = LocalDensity.current
    val textColor = if (standIn) {
        palette.foregroundVariant
    } else {
        styling.text(block.style.foregroundArgb, backdrop).takeOrElse {
            styling.inheritedText(palette.foreground, backdrop)
        }
    }
    val authored = remember(styling, backdrop, textColor, density) {
        BookDocumentAuthoredText(styling, backdrop, textColor, density)
    }
    val token = remember(sectionKey, identity) { "$sectionKey::$identity" }
    val viewportGeometry = LocalBookDocumentViewportGeometry.current
    val viewportText = remember(viewportGeometry, token, block.logicalStart, presentation) {
        viewportGeometry?.let { BookDocumentViewportText(sectionKey, block.logicalStart, presentation) }
    }
    DisposableEffect(viewportGeometry, viewportText, token) {
        if (viewportText != null) viewportGeometry?.texts?.set(token, viewportText)
        onDispose { viewportGeometry?.texts?.remove(token) }
    }
    val trackSelectionGeometry = selection?.shouldTrackGeometry(token) == true
    if (trackSelectionGeometry) {
        DisposableEffect(selection, token) {
            // Scrolling is unobserved while this leaf has no selection. Its next selection must
            // wait for the reattached position callback instead of publishing the old anchor.
            onDispose { selection.clearTextPosition(token) }
        }
    }
    val languageTag = block.style.languageTag
    val leaf = remember(token, chapterId, presentation, leadingSelectionText, separatorAfter, languageTag) {
        BookDocumentSelectableLeaf(
            token = token,
            chapterId = chapterId,
            fullText = presentation.text,
            insertedOffsets = presentation.insertedOffsets,
            leadingText = leadingSelectionText,
            separatorAfter = separatorAfter,
            languageTag = languageTag,
        )
    }
    DisposableEffect(selection, leaf) {
        selection?.registerText(leaf)
        onDispose { selection?.unregisterText(token) }
    }

    val searchMarks = LocalBookDocumentSearchMarks.current
    val contentStart = LocalBookDocumentContentStart.current
    val searchStart = canonicalStart?.let { contentStart + block.logicalStart + it }
    val marks = remember(searchMarks, sectionKey, searchStart, visibleText.length) {
        if (searchMarks == null || searchStart == null) {
            emptyList()
        } else {
            searchMarks.within(sectionKey, searchStart, visibleText.length)
        }
    }
    val matchClearance = LocalBookDocumentMatchClearance.current
    val shownMatchStart = searchStart?.let {
        searchMarks?.currentStartWithin(sectionKey, it, visibleText.length)
    }
    DisposableEffect(matchClearance, token, shownMatchStart != null) {
        onDispose { matchClearance?.onMatchGone(token) }
    }
    val fontSize = bookDocumentFontSize(block, textScale, baseFontSizeSp)
    val upright = LocalBookDocumentUprightGlyphs.current
    val textStyle = bookDocumentTextStyle(
        block,
        fontSize,
        fonts,
        typography,
        authored.textShadow(block.style.textShadow, textColor, backdrop),
        continuesParagraph,
        with(density) { (hangingRoomEm * BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * textScale).dp.toSp() },
    )
        .copy(color = textColor)
    val annotatedText = remember(
        presentation,
        fonts,
        links,
        inlineStyles,
        token,
        fontSize,
        selection,
        onAnchorClick,
        onExternalLinkClick,
        authored,
        marks,
        palette,
        upright,
        textStyle,
    ) {
        presentation.toSelectableAnnotatedString(
            links = links,
            fonts = fonts,
            inlineStyles = inlineStyles,
            token = token,
            baseFontSize = fontSize.value,
            linkColor = palette.accent,
            onLinkClick = { target ->
                if (selection?.consumeSelectionTap() != true) {
                    when (target) {
                        is BookDocumentLinkTarget.Anchor,
                        is BookDocumentLinkTarget.Resource,
                        is BookDocumentLinkTarget.Reference,
                        -> onAnchorClick(target)
                        is BookDocumentLinkTarget.External -> onExternalLinkClick(target.url)
                    }
                }
            },
            authored = authored,
            searchMarks = marks,
            searchMatchColor = palette.searchMatch,
            currentSearchMatchColor = palette.currentSearchMatch,
            // Blanked last, over the styles of links too
            verticalText = upright != null,
        ).let { upright?.hiding(it, textStyle) ?: it }
    }
    val quoteModifier = if (block.role.kind == BookDocumentBlockKind.QUOTE) {
        val quoteColor = palette.outline
        Modifier
            .drawBehind { drawRect(quoteColor, size = size.copy(width = ReadingMetrics.quoteRuleWidth.toPx())) }
            .padding(start = KatariTheme.spacing.m)
    } else {
        Modifier
    }

    // Read only as the right button goes down and while drawing, so laying the text out again recomposes nothing
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val hyphenMeasurer = if (LAYOUT_SHOWS_SOFT_HYPHENS && !endsInsideWord) null else rememberTextMeasurer()
    val markMeasurer = if (hasReadingMarks(inlineStyles, typography.readings)) rememberTextMeasurer() else null
    var textOrigin by remember { mutableStateOf(Offset.Zero) }
    var linkMenu by remember { mutableStateOf<Pair<String, Offset>?>(null) }
    val hasWebLinks = links.any { it.target is BookDocumentLinkTarget.External }
    Box(modifier = modifier) {
        BasicText(
            text = annotatedText,
            style = textStyle,
            onTextLayout = { result ->
                selection?.updateTextLayout(token, result)
                viewportText?.layout = result
                textLayout = result
            },
            modifier = Modifier
                .fillMaxWidth()
                .then(quoteModifier)
                .then(hyphenMeasurer?.let { Modifier.hyphenMarks(it, endsInsideWord) { textLayout } } ?: Modifier)
                .then(upright?.let { Modifier.uprightGlyphs(it) { textLayout } } ?: Modifier)
                .then(
                    markMeasurer?.let {
                        Modifier.readingMarks(it, presentation, inlineStyles, typography.readings, upright) {
                            textLayout
                        }
                    } ?: Modifier,
                )
                .then(
                    if (hasWebLinks) {
                        Modifier
                            .onPlaced { textOrigin = it.positionInParent() }
                            .secondaryClicks { position ->
                                // A selection keeps its own menu, wherever in the text the click lands
                                val url = textLayout?.webLinkAt(position, links)
                                    ?.takeIf { selection?.hasSelection != true }
                                url?.let { linkMenu = it to textOrigin + position } != null
                            }
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (matchClearance != null && shownMatchStart != null) {
                        Modifier.onGloballyPositioned { text ->
                            val character = textLayout?.getBoundingBox(presentation.start(shownMatchStart))
                            if (character != null) matchClearance.onMatchPlaced(token, text, character)
                        }
                    } else {
                        Modifier
                    },
                )
                .then(if (viewportText != null) Modifier.onGloballyPositioned { viewportText.placed(it) } else Modifier)
                .then(
                    if (trackSelectionGeometry) {
                        Modifier.onLayoutRectChanged(throttleMillis = 0, debounceMillis = 0) { bounds ->
                            selection.updateTextPosition(token, bounds.positionInWindow)
                        }
                    } else {
                        Modifier
                    },
                ),
        )
        linkMenu?.let { (url, position) -> BookDocumentLinkMenu(url, position) { linkMenu = null } }
    }
}
