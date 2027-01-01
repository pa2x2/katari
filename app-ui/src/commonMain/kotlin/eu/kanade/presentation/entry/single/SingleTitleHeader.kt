package eu.kanade.presentation.entry.single

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.child.resolve
import app.katari.entry.ui.cover.EntryCover
import app.katari.entry.ui.cover.toGridCoverType
import app.katari.entry.ui.length.text
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.CheckCircle
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.StatusLine
import app.katari.presentation.kit.list.ChapterLock
import app.katari.presentation.kit.surface.LeadArtwork
import app.katari.presentation.kit.surface.LeadArtworkPlace
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.WindowWidth
import app.katari.presentation.kit.window.currentWindowLayout
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entry.components.EntryCoverBesideText
import eu.kanade.presentation.entry.components.EntryHeaderText
import eu.kanade.presentation.entry.components.EntryInfoBox
import eu.kanade.presentation.entry.components.entryChapterDate
import eu.kanade.presentation.entry.components.entryHeaderCoverType
import eu.kanade.tachiyomi.data.coil.SourceImage
import eu.kanade.tachiyomi.source.entry.EntryContentRating
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What a single title is, and how far the person got through it. Its background art leads at the page's full width, with
 * the title beside the cover under it. A landscape cover leads the same way when there is no art, with the title alone
 * under it. Without either, or in a window too low for them, the title is beside the cover.
 */
@Composable
internal fun SingleTitleHeader(
    entry: Entry,
    chapter: EntryChapter?,
    /** The source's note on it, such as its price, or where its file is. */
    note: String?,
    lock: ChapterLock?,
    progress: EntryChildProgressLabel?,
    finishedAt: Long?,
    sourceName: String,
    isSourceMissing: Boolean,
    contentRating: EntryContentRating?,
    topPadding: Dp,
    bleed: PaddingValues,
    onCoverClicked: () -> Unit,
    onArtClicked: () -> Unit,
    onSourceClicked: () -> Unit,
    onOtherNamesClicked: () -> Unit,
    onSearch: (String) -> Unit,
    onTitleCut: (Boolean) -> Unit,
    onStartOver: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val art = entry.backgroundUrl?.let { SourceImage(entry.source, it) }
    val pictureLeads = (art != null || entryHeaderCoverType(entry) == EntryCover.Wide) && !currentWindowLayout().isShort
    val text = @Composable { textModifier: Modifier ->
        EntryHeaderText(
            entry = entry,
            facts = listOfNotNull(
                entry.length?.text(),
                chapter?.takeIf { it.dateText != null || it.dateUpload > 0L }?.let { entryChapterDate(it) },
            ),
            sourceName = sourceName,
            isSourceMissing = isSourceMissing,
            contentRating = contentRating,
            onSourceClick = onSourceClicked,
            onOtherNamesClick = onOtherNamesClicked,
            onSearch = onSearch,
            onTitleCut = onTitleCut,
            modifier = textModifier,
        )
    }
    val shownProgress = progress.takeIf { chapter?.read == false }

    Column(modifier = modifier) {
        when {
            !pictureLeads ->
                EntryInfoBox(topPadding, entry, onCoverClicked, backdropBleed = bleed) { text(Modifier) }
            art != null -> {
                LeadingArtwork(
                    picture = art,
                    description = stringResource(MR.strings.cover_viewer_page_art),
                    progress = shownProgress?.fraction,
                    topPadding = topPadding,
                    bleed = bleed,
                    onClick = onArtClicked,
                )
                EntryCoverBesideText(
                    entry = entry,
                    topPadding = KatariTheme.spacing.l,
                    onCoverClick = onCoverClicked,
                    verticalAlignment = Alignment.Top,
                ) { text(Modifier) }
            }
            else -> {
                LeadingArtwork(
                    picture = entry,
                    description = stringResource(MR.strings.manga_cover),
                    progress = shownProgress?.fraction,
                    topPadding = topPadding,
                    bleed = bleed,
                    onClick = onCoverClicked,
                )
                text(
                    Modifier.padding(
                        start = KatariTheme.spacing.contentInset,
                        top = KatariTheme.spacing.m,
                        end = KatariTheme.spacing.contentInset,
                    ),
                )
            }
        }
        note?.let {
            Text(
                text = it,
                role = TextRole.Supporting,
                tone = ContentTone.Secondary,
                modifier = Modifier.padding(
                    start = KatariTheme.spacing.contentInset,
                    top = KatariTheme.spacing.s,
                    end = KatariTheme.spacing.contentInset,
                ),
            )
        }
        SingleTitleStatus(
            chapter = chapter,
            lock = lock,
            progress = shownProgress,
            // A picture that leads shows it along its own edge
            drawsProgress = !pictureLeads,
            finishedAt = finishedAt,
            onStartOver = onStartOver,
        )
    }
}

@Composable
private fun LeadingArtwork(
    picture: Any,
    description: String,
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
            model = picture,
            contentDescription = description,
            contentScale = ContentScale.Crop,
            modifier = imageModifier,
        )
    }
}

/**
 * Where the person stands with the title: that it is locked at its source, part way through, with a way to start over,
 * or finished.
 */
@Composable
private fun SingleTitleStatus(
    chapter: EntryChapter?,
    lock: ChapterLock?,
    progress: EntryChildProgressLabel?,
    drawsProgress: Boolean,
    finishedAt: Long?,
    onStartOver: () -> Unit,
) {
    when {
        lock != null -> StatusLine(onClick = null) {
            StatusWords(lock.icon, ContentTone.Secondary, lock.state)
            Text(
                text = stringResource(MR.strings.chapter_locked_hint),
                role = TextRole.Supporting,
                tone = ContentTone.Secondary,
            )
        }
        progress != null -> StatusLine(
            onClick = null,
            progress = progress.fraction.takeIf { drawsProgress }?.let { { it } },
            underWay = false,
            actionLabel = stringResource(MR.strings.action_start_over),
            onAction = onStartOver,
        ) {
            Text(
                text = progress.resolve(currentPlatformContext()),
                role = TextRole.Body,
                tone = ContentTone.Secondary,
            )
        }
        chapter?.read == true -> StatusLine(onClick = null) {
            StatusWords(
                icon = MaterialSymbols.Rounded.CheckCircle,
                iconTone = ContentTone.Success,
                text = listOfNotNull(
                    stringResource(MR.strings.statistics_finished),
                    finishedAt?.let { relativeDateText(it) },
                ).joinToLine(),
            )
        }
    }
}

@Composable
private fun StatusWords(icon: ImageVector, iconTone: ContentTone, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tone = iconTone)
        Text(text = text, role = TextRole.Body, tone = ContentTone.Secondary)
    }
}
