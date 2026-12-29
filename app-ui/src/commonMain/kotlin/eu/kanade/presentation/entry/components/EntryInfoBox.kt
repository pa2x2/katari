package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

/** An entry's cover beside its header [text], an [EntryHeaderText], over its artwork, which ends above the text. */
@Composable
internal fun EntryInfoBox(
    appBarPadding: Dp,
    entry: Entry,
    onCoverClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdropBleed: PaddingValues = PaddingValues(),
    text: @Composable () -> Unit,
) {
    var textTop by remember { mutableIntStateOf(0) }
    Box(modifier = modifier) {
        EntryArtworkBackdrop(
            entry = entry,
            barHeight = appBarPadding,
            modifier = Modifier.matchParentSize(),
            bleed = backdropBleed,
            end = { textTop },
        )
        ContentOn(SurfaceContainer.Surface) {
            EntryCoverBesideText(
                entry = entry,
                topPadding = appBarPadding + KatariTheme.spacing.l,
                onCoverClick = onCoverClick,
                onTextPlaced = { textTop = it },
                text = text,
            )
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
    /** Told how far down the text starts, in pixels and with [topPadding]. */
    onTextPlaced: (Int) -> Unit = {},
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
        val height: Int
        val textTop: Int
        if (beside) {
            height = maxOf(cover.height, heading.height)
            textTop = verticalAlignment.align(heading.height, height)
        } else {
            textTop = cover.height + spacing.m.roundToPx()
            height = textTop + heading.height
        }
        layout(constraints.maxWidth, height) {
            onTextPlaced(topPadding.roundToPx() + textTop)
            cover.placeRelative(0, if (beside) verticalAlignment.align(cover.height, height) else 0)
            heading.placeRelative(if (beside) textStart else 0, textTop)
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
        title = entry.displayTitle,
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
