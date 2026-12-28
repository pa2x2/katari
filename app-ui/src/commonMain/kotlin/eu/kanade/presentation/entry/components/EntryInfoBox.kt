package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import app.katari.entry.ui.cover.EntryCover
import app.katari.entry.ui.cover.toGridCoverType
import app.katari.presentation.kit.surface.ContentOn
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.ui.di.LocalAppUiGraph
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** An entry's cover beside its header [text], an [EntryHeaderText], over its artwork. */
@Composable
internal fun EntryInfoBox(
    appBarPadding: Dp,
    entry: Entry,
    onCoverClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdropBleed: PaddingValues = PaddingValues(),
    text: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        EntryArtworkBackdrop(entry, Modifier.matchParentSize(), bleed = backdropBleed)
        ContentOn(SurfaceContainer.Surface) {
            EntryCoverBesideText(entry, appBarPadding + KatariTheme.spacing.l, onCoverClick, text = text)
        }
    }
}

/**
 * An entry's cover with its header [text] beside it, or under it where too little room is left beside, as at large text
 * sizes.
 */
@Composable
internal fun EntryCoverBesideText(
    entry: Entry,
    topPadding: Dp,
    onCoverClick: () -> Unit,
    verticalAlignment: Alignment.Vertical = Alignment.Bottom,
    text: @Composable () -> Unit,
) {
    val spacing = KatariTheme.spacing
    Layout(
        contents = listOf({ HeaderCover(entry, onClick = onCoverClick) }, text),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.contentInset, top = topPadding, end = spacing.contentInset),
    ) { (covers, texts), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val cover = covers.single().measure(loose)
        val textStart = cover.width + spacing.l.roundToPx()
        val beside = constraints.maxWidth - textStart >= headerTextMinWidth()
        val heading = texts.single().measure(
            if (beside) loose.copy(maxWidth = constraints.maxWidth - textStart) else loose,
        )
        if (beside) {
            val height = maxOf(cover.height, heading.height)
            layout(constraints.maxWidth, height) {
                cover.placeRelative(0, verticalAlignment.align(cover.height, height))
                heading.placeRelative(textStart, verticalAlignment.align(heading.height, height))
            }
        } else {
            val textTop = cover.height + spacing.m.roundToPx()
            layout(constraints.maxWidth, textTop + heading.height) {
                cover.placeRelative(0, 0)
                heading.placeRelative(0, textTop)
            }
        }
    }
}

@Composable
private fun HeaderCover(entry: Entry, onClick: () -> Unit) {
    val coverType = entryHeaderCoverType(entry)
    coverType(
        modifier = Modifier.entryHeaderCoverWidth(wide = coverType == EntryCover.Wide),
        raised = true,
        data = ImageRequest.Builder(LocalPlatformContext.current)
            .data(entry)
            .crossfade(true)
            .build(),
        contentDescription = stringResource(MR.strings.manga_cover),
        onClick = onClick,
    )
}

/** The shape of [entry]'s cover on its own page, which its source's covers share. */
@Composable
internal fun entryHeaderCoverType(entry: Entry): EntryCover {
    val catalogueFeature = LocalAppUiGraph.current.entryCatalogueFeature
    return remember(entry.source) {
        catalogueFeature.description(entry.source).itemOrientation.toGridCoverType()
    }
}
