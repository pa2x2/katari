package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.KeyboardArrowRight
import app.katari.icons.materialsymbols.roundedfilled.Warning
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.entryHeaderCoverWidth
import app.katari.presentation.kit.surface.ArtworkBackdrop
import app.katari.presentation.kit.surface.ContentOn
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.ui.di.LocalAppUiGraph
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.tachiyomi.data.coil.SourceImage
import eu.kanade.tachiyomi.source.entry.EntryContentRating
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryStatus
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.clickableNoIndication

/**
 * An entry's header: its cover beside its title, other names, people, status and source, and age rating. A line it knows
 * nothing for is left out. A merged entry's source is its main title's, followed by how many titles more it holds.
 */
@Composable
fun EntryInfoBox(
    appBarPadding: Dp,
    entry: Entry,
    contentRating: EntryContentRating?,
    sourceName: String,
    isStubSource: Boolean,
    titleCount: Int,
    onCoverClick: () -> Unit,
    onSourceClick: () -> Unit,
    onTitlesClick: (() -> Unit)?,
    onOtherNamesClick: () -> Unit,
    doSearch: (query: String, global: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    backdropBleed: PaddingValues = PaddingValues(),
) {
    Box(modifier = modifier) {
        ArtworkBackdrop(modifier = Modifier.matchParentSize(), bleed = backdropBleed) { imageModifier ->
            AsyncImage(
                model = ImageRequest.Builder(LocalPlatformContext.current)
                    .data(entry.backgroundUrl?.let { SourceImage(entry.source, it) } ?: entry)
                    // The cover above decodes this image at its own size at the same moment. In a shared memory cache
                    // entry, whichever decode finished last would be what later covers of this entry are drawn from,
                    // such as the merge sheet's, so they would differ from one visit to the next.
                    .memoryCacheKeyExtra(MEMORY_CACHE_PRESENTATION, BACKDROP_PRESENTATION)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = imageModifier,
            )
        }

        ContentOn(SurfaceContainer.Surface) {
            val spacing = KatariTheme.spacing
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = spacing.contentInset,
                        top = appBarPadding + spacing.l,
                        end = spacing.contentInset,
                    ),
                horizontalArrangement = Arrangement.spacedBy(spacing.l),
                verticalAlignment = Alignment.Bottom,
            ) {
                HeaderCover(entry, onClick = onCoverClick)
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    EntryTitle(entry.displayTitle, onSearch = { doSearch(it, true) })
                    if (entry.otherNames.isNotEmpty()) {
                        OtherNamesLink(names = entry.otherNames, onClick = onOtherNamesClick)
                    }
                    EntryPeople(entry, onSearch = { doSearch(it, true) })
                    StatusAndSource(
                        status = entry.status,
                        sourceName = sourceName,
                        isStubSource = isStubSource,
                        titleCount = titleCount,
                        onSourceClick = onSourceClick,
                        onTitlesClick = onTitlesClick,
                    )
                    if (contentRating != null) {
                        Text(
                            text = contentRating.label(),
                            role = TextRole.Body,
                            tone = ContentTone.Secondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCover(entry: Entry, onClick: () -> Unit) {
    val catalogueFeature = LocalAppUiGraph.current.entryCatalogueFeature
    val coverType = remember(entry.source) {
        catalogueFeature.description(entry.source).itemOrientation.toGridCoverType()
    }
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

@Composable
private fun EntryTitle(title: String, onSearch: (String) -> Unit) {
    val textClipboard = LocalAppUiGraph.current.textClipboard
    Text(
        text = title.ifBlank { stringResource(MR.strings.unknown_title) },
        role = TextRole.DetailTitle,
        modifier = Modifier.clickableNoIndication(
            onLongClick = { if (title.isNotBlank()) textClipboard.copy(title, title) },
            onClick = { if (title.isNotBlank()) onSearch(title) },
        ),
    )
}

/**
 * The author and artist on one line while they fit, each cut to a line of its own otherwise, since the About tab names
 * them in full. Pressing one searches for them, and holding one copies the name.
 */
@Composable
private fun EntryPeople(entry: Entry, onSearch: (String) -> Unit) {
    val textClipboard = LocalAppUiGraph.current.textClipboard
    val people = listOfNotNull(entry.author, entry.artist).filter(String::isNotBlank).distinct()
    if (people.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
        people.forEachIndexed { index, name ->
            Text(
                text = if (index < people.lastIndex) "$name," else name,
                role = TextRole.Body,
                tone = ContentTone.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickableNoIndication(
                    onLongClick = { textClipboard.copy(name, name) },
                    onClick = { onSearch(name) },
                ),
            )
        }
    }
}

@Composable
private fun StatusAndSource(
    status: EntryStatus,
    sourceName: String,
    isStubSource: Boolean,
    titleCount: Int,
    onSourceClick: () -> Unit,
    onTitlesClick: (() -> Unit)?,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "${status.presentation().label} · ",
            role = TextRole.Body,
            tone = ContentTone.Secondary,
            maxLines = 1,
        )
        if (isStubSource) {
            Icon(
                imageVector = MaterialSymbols.RoundedFilled.Warning,
                contentDescription = null,
                modifier = Modifier
                    .padding(end = KatariTheme.spacing.xs)
                    .size(KatariTheme.sizes.iconSmall),
                tone = ContentTone.Error,
            )
        }
        Text(
            text = sourceName,
            modifier = Modifier
                .weight(1f, fill = false)
                .clickableNoIndication(onClick = onSourceClick),
            role = TextRole.Body,
            tone = ContentTone.Secondary,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
        )
        if (titleCount > 1 && onTitlesClick != null) MoreTitlesLink(titleCount, onTitlesClick)
    }
}

/** How many titles a merged entry holds besides the one whose source is named before it, opening the list of them. */
@Composable
private fun MoreTitlesLink(titleCount: Int, onClick: () -> Unit) {
    val titles = pluralStringResource(MR.plurals.merge_target_titles, titleCount, titleCount)
    Row(
        modifier = Modifier
            .clickableNoIndication(onClick = onClick)
            .padding(start = KatariTheme.spacing.xs)
            .clearAndSetSemantics { contentDescription = titles },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = "+${titleCount - 1}", role = TextRole.Body, tone = ContentTone.Primary, maxLines = 1)
        Icon(
            imageVector = MaterialSymbols.AutoMirroredRounded.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(KatariTheme.sizes.iconSmall),
            tone = ContentTone.Primary,
        )
    }
}

private const val MEMORY_CACHE_PRESENTATION = "presentation"
private const val BACKDROP_PRESENTATION = "backdrop"
