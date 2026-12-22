package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Brush
import app.katari.icons.materialsymbols.rounded.Person
import app.katari.icons.materialsymbols.roundedfilled.Warning
import app.katari.presentation.core.entry.EntryCover
import app.katari.presentation.core.entry.toGridCoverType
import app.katari.presentation.kit.content.EntryMetrics
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.surface.ContentOn
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.ui.di.LocalAppUiGraph
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryStatus
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.clickableNoIndication

/** An entry's header: its cover above ([coverAbove], a tall pane of its own) or beside its title, people, status and source. */
@Composable
fun EntryInfoBox(
    coverAbove: Boolean,
    appBarPadding: Dp,
    entry: Entry,
    sourceName: String,
    isStubSource: Boolean,
    titleCount: Int,
    onCoverClick: () -> Unit,
    onSourceClick: () -> Unit,
    onTitlesClick: (() -> Unit)?,
    doSearch: (query: String, global: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    backdropBleed: PaddingValues = PaddingValues(),
) {
    val catalogueFeature = LocalAppUiGraph.current.entryCatalogueFeature
    val coverType = remember(entry.source) {
        catalogueFeature.description(entry.source).itemOrientation.toGridCoverType()
    }

    Box(modifier = modifier) {
        EntryArtworkBackdrop(entry, Modifier.matchParentSize(), bleed = backdropBleed)

        ContentOn(SurfaceContainer.Surface) {
            if (!coverAbove) {
                EntryAndSourceTitlesSmall(
                    appBarPadding = appBarPadding,
                    entry = entry,
                    sourceName = sourceName,
                    isStubSource = isStubSource,
                    titleCount = titleCount,
                    coverType = coverType,
                    onCoverClick = onCoverClick,
                    onSourceClick = onSourceClick,
                    onTitlesClick = onTitlesClick,
                    doSearch = doSearch,
                )
            } else {
                EntryAndSourceTitlesLarge(
                    appBarPadding = appBarPadding,
                    entry = entry,
                    sourceName = sourceName,
                    isStubSource = isStubSource,
                    titleCount = titleCount,
                    coverType = coverType,
                    onCoverClick = onCoverClick,
                    onSourceClick = onSourceClick,
                    onTitlesClick = onTitlesClick,
                    doSearch = doSearch,
                )
            }
        }
    }
}

@Composable
private fun EntryAndSourceTitlesLarge(
    appBarPadding: Dp,
    entry: Entry,
    sourceName: String,
    isStubSource: Boolean,
    titleCount: Int,
    coverType: EntryCover,
    onCoverClick: () -> Unit,
    onSourceClick: () -> Unit,
    onTitlesClick: (() -> Unit)?,
    doSearch: (query: String, global: Boolean) -> Unit,
) {
    val spacing = KatariTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.contentInset, top = appBarPadding + spacing.l, end = spacing.contentInset),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        coverType(
            modifier = Modifier
                .fillMaxWidth(TABLET_COVER_WIDTH_FRACTION),
            raised = true,
            data = ImageRequest.Builder(LocalPlatformContext.current)
                .data(entry)
                .crossfade(true)
                .build(),
            contentDescription = stringResource(MR.strings.manga_cover),
            onClick = onCoverClick,
        )
        Spacer(modifier = Modifier.height(spacing.l))
        EntryContentInfo(
            title = entry.displayTitle,
            author = entry.author,
            artist = entry.artist,
            status = entry.status,
            sourceName = sourceName,
            isStubSource = isStubSource,
            titleCount = titleCount,
            onSourceClick = onSourceClick,
            onTitlesClick = onTitlesClick,
            doSearch = doSearch,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EntryAndSourceTitlesSmall(
    appBarPadding: Dp,
    entry: Entry,
    sourceName: String,
    isStubSource: Boolean,
    titleCount: Int,
    coverType: EntryCover,
    onCoverClick: () -> Unit,
    onSourceClick: () -> Unit,
    onTitlesClick: (() -> Unit)?,
    doSearch: (query: String, global: Boolean) -> Unit,
) {
    val spacing = KatariTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.contentInset, top = appBarPadding + spacing.l, end = spacing.contentInset),
        horizontalArrangement = Arrangement.spacedBy(spacing.l),
        verticalAlignment = Alignment.Bottom,
    ) {
        coverType(
            modifier = Modifier
                .sizeIn(
                    maxWidth = if (coverType == EntryCover.Wide) {
                        EntryMetrics.headerWideCoverMaxWidth
                    } else {
                        EntryMetrics.headerCoverMaxWidth
                    },
                ),
            raised = true,
            data = ImageRequest.Builder(LocalPlatformContext.current)
                .data(entry)
                .crossfade(true)
                .build(),
            contentDescription = stringResource(MR.strings.manga_cover),
            onClick = onCoverClick,
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            EntryContentInfo(
                title = entry.displayTitle,
                author = entry.author,
                artist = entry.artist,
                status = entry.status,
                sourceName = sourceName,
                isStubSource = isStubSource,
                titleCount = titleCount,
                onSourceClick = onSourceClick,
                onTitlesClick = onTitlesClick,
                doSearch = doSearch,
            )
        }
    }
}

@Composable
private fun ColumnScope.EntryContentInfo(
    title: String,
    author: String?,
    artist: String?,
    status: EntryStatus,
    sourceName: String,
    isStubSource: Boolean,
    titleCount: Int,
    onSourceClick: () -> Unit,
    onTitlesClick: (() -> Unit)?,
    doSearch: (query: String, global: Boolean) -> Unit,
    textAlign: TextAlign? = null,
) {
    val statusPresentation = status.presentation()
    val spacing = KatariTheme.spacing
    EntryTitle(title, doSearch, textAlign = textAlign)

    Spacer(modifier = Modifier.height(spacing.xxs))

    if (titleCount > 1 && onTitlesClick != null) {
        MergedTitlesLink(count = titleCount, onClick = onTitlesClick)
        Spacer(modifier = Modifier.height(spacing.xxs))
    }

    EntryPeople(
        author = author?.takeIf(String::isNotBlank),
        artist = artist,
        doSearch = doSearch,
        unknownAuthor = stringResource(MR.strings.unknown_author),
        textAlign = textAlign,
    )

    Spacer(modifier = Modifier.height(spacing.xxs))

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = statusPresentation.icon,
            contentDescription = null,
            modifier = Modifier
                .padding(end = spacing.xs)
                .size(KatariTheme.sizes.iconSmall),
            tone = ContentTone.Secondary,
        )
        Text(
            text = statusPresentation.label,
            role = TextRole.Body,
            tone = ContentTone.Secondary,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
        )
        Text(text = ENTRY_FACTS_SEPARATOR, role = TextRole.Body, tone = ContentTone.Secondary)
        EntrySourceName(sourceName, isMissing = isStubSource, onClick = onSourceClick)
    }
}

private const val TABLET_COVER_WIDTH_FRACTION = 0.65f
