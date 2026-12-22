package eu.kanade.presentation.entry.single

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.child.resolve
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.CheckCircle
import app.katari.presentation.kit.content.EntryMetrics
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.StatusLine
import app.katari.presentation.kit.surface.ContentOn
import app.katari.presentation.kit.surface.LeadArtwork
import app.katari.presentation.kit.surface.LeadArtworkPlace
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.WindowWidth
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.ui.di.LocalAppUiGraph
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entry.components.ENTRY_FACTS_SEPARATOR
import eu.kanade.presentation.entry.components.EntryArtworkBackdrop
import eu.kanade.presentation.entry.components.EntryCover
import eu.kanade.presentation.entry.components.EntryPeople
import eu.kanade.presentation.entry.components.EntrySourceName
import eu.kanade.presentation.entry.components.EntryTitle
import eu.kanade.presentation.entry.components.entryChapterDate
import eu.kanade.presentation.entry.components.toGridCoverType
import eu.kanade.presentation.entry.text
import eu.kanade.tachiyomi.data.coil.SourceImage
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What a single title is, and how far the person got through it. A landscape picture leads at the page's full width,
 * with the title under it; a portrait cover, or a window too low for that, puts the title beside the cover.
 */
@Composable
internal fun SingleTitleHeader(
    entry: Entry,
    chapter: EntryChapter?,
    progress: EntryChildProgressLabel?,
    finishedAt: Long?,
    sourceName: String,
    isSourceMissing: Boolean,
    topPadding: Dp,
    bleed: PaddingValues,
    onCoverClicked: () -> Unit,
    onSourceClicked: () -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,
    onStartOver: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalogueFeature = LocalAppUiGraph.current.entryCatalogueFeature
    val coverType = remember(entry.source) {
        catalogueFeature.description(entry.source).itemOrientation.toGridCoverType()
    }
    val hasLandscapeArt = coverType == EntryCover.Wide || entry.backgroundUrl != null
    val artLeads = hasLandscapeArt && !currentWindowLayout().isShort
    val text = @Composable {
        SingleTitleText(entry, chapter, sourceName, isSourceMissing, onSourceClicked, onSearch)
    }
    val shownProgress = progress.takeIf { chapter?.read == false }

    Column(modifier = modifier) {
        if (artLeads) {
            LeadingArtwork(entry, shownProgress?.fraction, topPadding, bleed, onCoverClicked)
            Column(
                Modifier.padding(
                    start = KatariTheme.spacing.contentInset,
                    top = KatariTheme.spacing.m,
                    end = KatariTheme.spacing.contentInset,
                ),
            ) { text() }
        } else {
            CoverBesideText(entry, coverType, topPadding, bleed, onCoverClicked, text)
        }
        SingleTitleStatus(
            chapter = chapter,
            progress = shownProgress,
            // Artwork that leads shows it along its own edge
            drawsProgress = !artLeads,
            finishedAt = finishedAt,
            onStartOver = onStartOver,
        )
    }
}

@Composable
private fun LeadingArtwork(
    entry: Entry,
    progress: Float?,
    topPadding: Dp,
    bleed: PaddingValues,
    onClick: () -> Unit,
) {
    val edgeToEdge = currentWindowLayout().width == WindowWidth.Compact
    LeadArtwork(
        place = if (edgeToEdge) LeadArtworkPlace.UnderAppBar(topPadding, bleed) else LeadArtworkPlace.Card,
        onClick = onClick,
        progress = progress,
        modifier = if (edgeToEdge) {
            Modifier
        } else {
            Modifier.padding(
                start = KatariTheme.spacing.contentInset,
                top = topPadding + KatariTheme.spacing.s,
                end = KatariTheme.spacing.contentInset,
            )
        },
    ) { imageModifier ->
        AsyncImage(
            model = entry.backgroundUrl?.let { SourceImage(entry.source, it) } ?: entry,
            contentDescription = stringResource(MR.strings.manga_cover),
            contentScale = ContentScale.Crop,
            modifier = imageModifier,
        )
    }
}

@Composable
private fun CoverBesideText(
    entry: Entry,
    coverType: EntryCover,
    topPadding: Dp,
    bleed: PaddingValues,
    onCoverClicked: () -> Unit,
    text: @Composable () -> Unit,
) {
    val spacing = KatariTheme.spacing
    Box {
        EntryArtworkBackdrop(entry, Modifier.matchParentSize(), bleed = bleed)
        ContentOn(SurfaceContainer.Surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.contentInset, top = topPadding + spacing.l, end = spacing.contentInset),
                horizontalArrangement = Arrangement.spacedBy(spacing.l),
                verticalAlignment = Alignment.Bottom,
            ) {
                coverType(
                    data = entry,
                    modifier = Modifier.widthIn(
                        max = if (coverType == EntryCover.Wide) {
                            EntryMetrics.headerWideCoverMaxWidth
                        } else {
                            EntryMetrics.headerCoverMaxWidth
                        },
                    ),
                    contentDescription = stringResource(MR.strings.manga_cover),
                    raised = true,
                    onClick = onCoverClicked,
                )
                Column { text() }
            }
        }
    }
}

@Composable
private fun SingleTitleText(
    entry: Entry,
    chapter: EntryChapter?,
    sourceName: String,
    isSourceMissing: Boolean,
    onSourceClicked: () -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
        EntryTitle(entry.displayTitle, onSearch)
        EntryPeople(author = entry.author?.takeIf(String::isNotBlank), artist = entry.artist, doSearch = onSearch)
        FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
            val facts = listOfNotNull(
                entry.length?.text(),
                chapter?.takeIf { it.dateText != null || it.dateUpload > 0L }?.let { entryChapterDate(it) },
            )
            facts.forEach {
                Text(text = it + ENTRY_FACTS_SEPARATOR, role = TextRole.Body, tone = ContentTone.Secondary)
            }
            EntrySourceName(sourceName, isMissing = isSourceMissing, onClick = onSourceClicked)
        }
    }
}

/** Where the person stands with the title: part way through, with a way to start over, or finished. */
@Composable
private fun SingleTitleStatus(
    chapter: EntryChapter?,
    progress: EntryChildProgressLabel?,
    drawsProgress: Boolean,
    finishedAt: Long?,
    onStartOver: () -> Unit,
) {
    if (progress != null) {
        val fraction = progress.fraction.takeIf { drawsProgress }
        StatusLine(
            onClick = null,
            progress = fraction?.let { { it } },
            actionLabel = stringResource(MR.strings.action_start_over),
            onAction = onStartOver,
        ) {
            Text(
                text = progress.resolve(currentPlatformContext()),
                role = TextRole.Body,
                tone = ContentTone.Secondary,
            )
        }
    } else if (chapter?.read == true) {
        StatusLine(onClick = null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(MaterialSymbols.Rounded.CheckCircle, contentDescription = null, tone = ContentTone.Success)
                Text(
                    text = listOfNotNull(
                        stringResource(MR.strings.statistics_finished),
                        finishedAt?.let { relativeDateText(it) },
                    ).joinToString(" · "),
                    role = TextRole.Body,
                    tone = ContentTone.Secondary,
                )
            }
        }
    }
}
