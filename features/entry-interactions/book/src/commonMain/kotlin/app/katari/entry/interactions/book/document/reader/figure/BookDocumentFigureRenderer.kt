package app.katari.entry.interactions.book.document.reader.figure

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import app.katari.entry.interactions.book.document.model.BookDocumentAlignment
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.model.BookDocumentTextDirection
import app.katari.entry.interactions.book.document.reader.BOOK_DOCUMENT_BASE_TEXT_SIZE_SP
import app.katari.entry.interactions.book.document.reader.BookDocumentRichTextRenderer
import app.katari.entry.interactions.book.document.reader.BookDocumentSelectableText
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentChapterSelection
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentMeasuringOnly
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentResourceDecoding
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentTypography
import app.katari.entry.interactions.book.document.reader.input.secondaryClicks
import app.katari.entry.interactions.book.document.reader.picture.BookDocumentPictureMenu
import app.katari.entry.interactions.book.document.reader.picture.BookDocumentPictureViewer
import app.katari.entry.interactions.book.document.reader.picture.rememberBookDocumentPictureHandOn
import app.katari.entry.interactions.book.document.resource.BookDocumentImageHeaders
import app.katari.entry.interactions.book.document.resource.PROSE_IMAGE_RESOURCE_REQUIREMENT
import app.katari.entry.interactions.book.document.resource.ProseImage
import app.katari.entry.interactions.book.document.resource.ProseImageHeader
import app.katari.entry.interactions.book.document.resource.decodeValidatedProseImage
import app.katari.entry.interactions.book.document.resource.readProseImageHeader
import app.katari.entry.interactions.book.preparation.BookPublicationResourceLoader
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Bounded, composition-scoped figure resource renderer. A lazy list forgets a row's bitmap once it scrolls away,
 * so the figure takes its height from the image header whenever that is known: a row that grew only when its
 * bitmap arrived would push the rows below it down while it sits at the top of the viewport.
 */
@Composable
internal fun BookDocumentFigureRenderer(
    content: BookDocumentBlockContent.Figure,
    block: BookDocumentBlock,
    selectionIdentity: String,
    resourceLoader: BookPublicationResourceLoader?,
    onAnchorClick: (BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
) {
    val selection = LocalBookDocumentChapterSelection.current
    val resourceId = content.image.resourceId
    val resourceGeneration = resourceLoader?.generation?.collectAsState()?.value ?: 0
    var retryGeneration by remember(resourceId) { mutableIntStateOf(0) }
    val decoding = LocalBookDocumentResourceDecoding.current
    val measuringOnly = LocalBookDocumentMeasuringOnly.current
    var viewing by remember(resourceId) { mutableStateOf(false) }
    var pictureMenu by remember(resourceId) { mutableStateOf<Offset?>(null) }
    val handOn = rememberBookDocumentPictureHandOn()
    var header by remember(resourceLoader, resourceId) {
        mutableStateOf(resourceLoader?.let { BookDocumentImageHeaders.cached(it, resourceId) })
    }
    val emDp = BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * LocalBookDocumentTypography.current.textScale
    val alignment = when (block.style.alignment) {
        BookDocumentAlignment.CENTER, BookDocumentAlignment.JUSTIFY, null -> Alignment.TopCenter
        BookDocumentAlignment.END -> AbsoluteAlignment.TopRight
        BookDocumentAlignment.START ->
            if (block.style.direction == BookDocumentTextDirection.RIGHT_TO_LEFT) {
                AbsoluteAlignment.TopRight
            } else {
                AbsoluteAlignment.TopLeft
            }
    }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
        val density = LocalDensity.current
        val rowWidth = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
        fun ProseImageHeader.displaySize(): IntSize =
            content.image.size.displaySize(this, rowWidth, with(density) { emDp.dp.toPx() }, density)
        val imageResult by produceState<Result<ProseImage>?>(
            initialValue = null,
            resourceId,
            resourceLoader,
            content.image.size,
            emDp,
            rowWidth,
            retryGeneration,
            resourceGeneration,
            decoding,
        ) {
            if (measuringOnly) return@produceState
            value = if (resourceLoader == null) {
                Result.failure(IllegalStateException("Image resource unavailable"))
            } else {
                runCatching {
                    val resource = resourceLoader.load(
                        resourceId = resourceId,
                        acceptedMediaTypes = PROSE_IMAGE_RESOURCE_REQUIREMENT.acceptedMediaTypes,
                        maxBytes = PROSE_IMAGE_RESOURCE_REQUIREMENT.maxBytes,
                    ).getOrThrow()
                    val (decodedHeader, image) = withContext(Dispatchers.Default) {
                        val declared = readProseImageHeader(resource.bytes, resource.mediaType, decoding)
                        val size = declared.displaySize()
                        declared to decodeValidatedProseImage(
                            bytes = resource.bytes,
                            mediaType = resource.mediaType,
                            targetWidthPx = size.width,
                            targetHeightPx = size.height,
                            decoding = decoding,
                        )
                    }
                    BookDocumentImageHeaders.record(resourceLoader, resourceId, decodedHeader)
                    header = decodedHeader
                    image
                }
            }
        }
        val image = imageResult?.getOrNull()
        val alternativeText = content.image.alternativeText?.text
        val captionText = content.caption?.text
        DisposableEffect(image) { onDispose { image?.release() } }
        val imageModifier = header
            ?.let { with(density) { Modifier.size(it.displaySize().toSize().toDpSize()) } }
            ?: Modifier.fillMaxWidth()
        when {
            image != null -> Box {
                Image(
                    bitmap = image.bitmap,
                    contentDescription = when {
                        content.image.decorative -> null
                        alternativeText != null -> alternativeText
                        captionText != null -> captionText
                        else -> stringResource(MR.strings.book_document_image_description_unavailable)
                    },
                    contentScale = ContentScale.Fit,
                    modifier = imageModifier
                        .pressable(
                            onClick = { selection?.handleReaderTap { viewing = true } ?: run { viewing = true } },
                        )
                        .secondaryClicks { position ->
                            // A selection keeps its own menu, wherever the click lands
                            val opens = resourceLoader != null && selection?.hasSelection != true
                            if (opens) pictureMenu = position
                            opens
                        },
                )
                val menuPosition = pictureMenu
                if (menuPosition != null && resourceLoader != null) {
                    BookDocumentPictureMenu(
                        resourceId = resourceId,
                        resourceLoader = resourceLoader,
                        handOn = handOn,
                        position = menuPosition,
                        onOpen = { viewing = true },
                        onDismissRequest = { pictureMenu = null },
                    )
                }
            }
            imageResult == null -> Box(modifier = imageModifier) {
                DisableSelection {
                    Text(stringResource(MR.strings.book_document_image_loading), role = TextRole.ItemTitle)
                }
            }
            else -> {
                val fallback = content.image.alternativeText
                val fallbackText = fallback?.text ?: stringResource(platformPresentation.pointer.imageUnavailableLabel)
                BookDocumentSelectableText(
                    text = fallbackText,
                    links = fallback?.links.orEmpty(),
                    inlineStyles = fallback?.inlineStyles.orEmpty(),
                    identity = "$selectionIdentity:image-fallback",
                    block = block,
                    separatorAfter = if (content.caption == null) "\n\n" else "\n",
                    onAnchorClick = onAnchorClick,
                    onExternalLinkClick = onExternalLinkClick,
                    standIn = true,
                    modifier = Modifier.pressable(
                        onClick = { selection?.handleReaderTap { retryGeneration++ } ?: run { retryGeneration++ } },
                    ),
                )
            }
        }
    }
    if (viewing && resourceLoader != null) {
        BookDocumentPictureViewer(
            resourceId = resourceId,
            resourceLoader = resourceLoader,
            contentDescription = content.image.alternativeText?.text ?: content.caption?.text,
            onDismissRequest = { viewing = false },
        )
    }
    content.caption?.let {
        BookDocumentRichTextRenderer(
            value = it,
            identity = "$selectionIdentity:caption",
            block = block,
            onAnchorClick = onAnchorClick,
            onExternalLinkClick = onExternalLinkClick,
            separatorAfter = "\n\n",
            modifier = Modifier.padding(top = KatariTheme.spacing.s),
        )
    }
}
