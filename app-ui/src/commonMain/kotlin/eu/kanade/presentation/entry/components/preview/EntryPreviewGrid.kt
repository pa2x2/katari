package eu.kanade.presentation.entry.components.preview

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import app.katari.core.image.animation.animationVisibility
import app.katari.core.image.animation.rememberAnimationVisibility
import app.katari.core.image.progressive.ProgressiveImageState
import app.katari.core.image.progressive.rememberProgressivePreview
import app.katari.entry.interactions.media.EntryPreviewPage
import app.katari.entry.interactions.media.EntryPreviewPageStatus
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.roundedfilled.BrokenImage
import app.katari.presentation.kit.content.EntryMetrics
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.progress.CircularProgressIndicator
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.surface.Card
import app.katari.presentation.kit.surface.CardStyle
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import eu.kanade.tachiyomi.ui.entry.preview.PreviewPage
import kotlinx.coroutines.flow.flowOf
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

enum class PreviewSizeUi {
    SMALL,
    MEDIUM,
    LARGE,
    EXTRA_LARGE,
    ;

    internal val tileWidth: Dp
        get() = when (this) {
            SMALL -> EntryMetrics.previewTileSmall
            MEDIUM -> EntryMetrics.previewTileMedium
            LARGE -> EntryMetrics.previewTileLarge
            EXTRA_LARGE -> EntryMetrics.previewTileExtraLarge
        }
}

private val PreviewGridSpacing = KatariTheme.spacing.m

internal fun previewGridColumnCount(
    size: PreviewSizeUi,
    availableWidth: Dp,
): Int {
    return ((availableWidth + PreviewGridSpacing) / (size.tileWidth + PreviewGridSpacing))
        .toInt()
        .coerceAtLeast(1)
}

@Composable
internal fun PreviewGrid(
    pages: List<PreviewPage>,
    size: PreviewSizeUi,
    chapterId: Long?,
    onPageLoad: (Int) -> Unit,
    onPageClick: ((Long, Int) -> Unit)?,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = previewGridColumnCount(size, maxWidth)
        val rows = pages.chunked(columns)

        Column(verticalArrangement = Arrangement.spacedBy(PreviewGridSpacing)) {
            rows.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(PreviewGridSpacing),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    row.forEach { previewPage ->
                        EntryPreviewTile(
                            previewPage = previewPage,
                            chapterId = chapterId,
                            modifier = Modifier.weight(1f),
                            onPageLoad = onPageLoad,
                            onPageClick = onPageClick,
                        )
                    }
                    repeat(columns - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** One page of a preview, loaded once it shows; a tap opens the entry there. */
@Composable
internal fun EntryPreviewTile(
    previewPage: PreviewPage,
    chapterId: Long?,
    onPageLoad: (Int) -> Unit,
    onPageClick: ((Long, Int) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val status by previewPage.page.status.collectAsState()
    val progress by previewPage.page.progress.collectAsState()
    val progressiveImageFlow = remember(previewPage.page.progressiveImageState) {
        previewPage.page.progressiveImageState ?: flowOf<ProgressiveImageState?>(null)
    }
    val progressiveImage by progressiveImageFlow.collectAsState(initial = null)
    val animationVisibility = rememberAnimationVisibility()
    val progressivePreview = rememberProgressivePreview(progressiveImage, animationVisibility)
    val progressiveBitmap = progressivePreview.image
    val keepProgressiveAnimation = progressivePreview.keepsAnimation

    Card(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(PREVIEW_PAGE_RATIO)
            .animationVisibility(animationVisibility),
        style = CardStyle.Outlined,
        onClick = if (onPageClick != null && previewPage.page.isOpenable(chapterId)) {
            {
                chapterId
                    ?.takeIf { previewPage.page.canOpen }
                    ?.let { onPageClick(it, previewPage.page.index) }
            }
        } else {
            null
        },
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            progressiveBitmap?.let { bitmap ->
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(PREVIEW_PAGE_RATIO),
                )
            }
            when (status) {
                EntryPreviewPageStatus.Ready -> {
                    if (!keepProgressiveAnimation) {
                        EntryPreviewImage(page = previewPage.page)
                    }
                }
                EntryPreviewPageStatus.Queued,
                EntryPreviewPageStatus.LoadingPage,
                EntryPreviewPageStatus.DownloadingImage,
                -> {
                    LaunchedEffect(previewPage.page.index) {
                        onPageLoad(previewPage.page.index)
                    }
                    if (progressiveBitmap == null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                        ) {
                            if (status == EntryPreviewPageStatus.DownloadingImage && progress in 0..100) {
                                CircularProgressIndicator(progress = { progress / 100f })
                            } else {
                                LoadingIndicator()
                            }
                            Text(
                                text = when (status) {
                                    EntryPreviewPageStatus.DownloadingImage -> stringResource(
                                        MR.strings.ext_downloading,
                                    )
                                    else -> stringResource(MR.strings.loading)
                                },
                                role = TextRole.Supporting,
                            )
                        }
                    } else if (status == EntryPreviewPageStatus.DownloadingImage) {
                        CircularProgressIndicator(
                            progress = { (progress.coerceIn(0, 100)) / 100f },
                            modifier = Modifier.size(KatariTheme.sizes.iconLarge),
                        )
                    }
                }
                is EntryPreviewPageStatus.Error -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.RoundedFilled.BrokenImage,
                            contentDescription = null,
                        )
                        Text(
                            text = stringResource(MR.strings.error),
                            role = TextRole.Supporting,
                        )
                    }
                }
            }
        }
    }
}

internal fun EntryPreviewPage.isOpenable(chapterId: Long?): Boolean {
    return canOpen && chapterId != null
}

@Composable
private fun EntryPreviewImage(
    page: EntryPreviewPage,
) {
    AsyncImage(
        model = ImageRequest.Builder(LocalPlatformContext.current)
            .data(page.imageModel)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .diskCachePolicy(CachePolicy.DISABLED)
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        onSuccess = { page.onFinalImageReady() },
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(PREVIEW_PAGE_RATIO),
    )
}

private const val PREVIEW_PAGE_RATIO = 0.72f
