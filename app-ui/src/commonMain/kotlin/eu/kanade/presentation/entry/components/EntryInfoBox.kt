package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/** An entry's cover with its header [text] beside it. */
@Composable
internal fun EntryCoverBesideText(
    entry: Entry,
    topPadding: Dp,
    onCoverClick: () -> Unit,
    verticalAlignment: Alignment.Vertical = Alignment.Bottom,
    text: @Composable () -> Unit,
) {
    val spacing = KatariTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.contentInset, top = topPadding, end = spacing.contentInset),
        horizontalArrangement = Arrangement.spacedBy(spacing.l),
        verticalAlignment = verticalAlignment,
    ) {
        HeaderCover(entry, onClick = onCoverClick)
        text()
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
