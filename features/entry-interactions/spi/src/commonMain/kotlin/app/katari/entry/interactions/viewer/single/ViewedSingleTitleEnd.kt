package app.katari.entry.interactions.viewer.single

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import app.katari.entry.interactions.viewer.single.ViewedSingleTitle.RelatedTitles
import app.katari.entry.ui.cover.InLibraryBadge
import app.katari.entry.ui.cover.SingleOrSeriesBadge
import app.katari.entry.ui.cover.toGridCoverType
import app.katari.entry.ui.grid.EntryComfortableGridItem
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Favorite
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.icons.materialsymbols.rounded.RestartAlt
import app.katari.icons.materialsymbols.roundedfilled.Favorite
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.OneTabStop
import app.katari.presentation.kit.focus.takesOffer
import app.katari.presentation.kit.layout.coverShelfWidth
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.mascot.PonFace
import app.katari.presentation.kit.surface.ContentOn
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.currentWindowLayout
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.asEntryCover
import tachiyomi.domain.library.model.CoverSize
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What a reader shows after the last page of [single]: that it is finished, then [ViewedSingleTitleEnd]. It isn't
 * [read] when its last page failed to load.
 */
@Composable
fun FinishedSingleTitle(single: ViewedSingleTitle, read: Boolean, onAgain: () -> Unit, modifier: Modifier = Modifier) {
    val title by single.title.collectAsState()
    ContentOn(SurfaceContainer.Surface) {
        Column(
            modifier = modifier.widthIn(max = KatariTheme.sizes.readableWidth).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.l),
        ) {
            if (!currentWindowLayout().isShort) Pon(PonFace.Delighted)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(if (read) MR.strings.transition_finished else MR.strings.transition_current),
                    role = TextRole.Label,
                    tone = ContentTone.Secondary,
                )
                Text(title?.displayTitle.orEmpty(), role = TextRole.ItemTitle, textAlign = TextAlign.Center)
            }
            ViewedSingleTitleEnd(single, onAgain)
        }
    }
}

/**
 * What a viewer offers once [single] ends, where a series has its next chapter: opening it [again][onAgain], keeping
 * it, its details page, and the titles its source relates to it. Nothing opens by itself. [onDismiss] puts it away to
 * go back to where the title ended, for a viewer it covers.
 */
@Composable
fun ViewedSingleTitleEnd(
    single: ViewedSingleTitle,
    onAgain: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
) {
    val title by single.title.collectAsState()
    val related by single.related.collectAsState()
    LaunchedEffect(single) { single.loadRelated() }
    val entry = title ?: return
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.l),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s, Alignment.CenterHorizontally),
        ) {
            val again = stringResource(single.againLabel(entry))
            Button(
                label = again,
                onClick = onAgain,
                modifier = Modifier.takesOffer(again, onAgain),
                icon = MaterialSymbols.Rounded.RestartAlt,
            )
            Button(
                label = stringResource(if (entry.favorite) MR.strings.in_library else MR.strings.add_to_library),
                onClick = single::toggleLibrary,
                style = ButtonStyle.Tonal,
                icon = if (entry.favorite) {
                    MaterialSymbols.RoundedFilled.Favorite
                } else {
                    MaterialSymbols.Rounded.Favorite
                },
            )
            Button(
                label = stringResource(MR.strings.action_details),
                onClick = single::openDetails,
                style = ButtonStyle.Tonal,
                icon = MaterialSymbols.Rounded.Info,
            )
            onDismiss?.let {
                Button(stringResource(MR.strings.action_close), onClick = it, style = ButtonStyle.Text)
            }
        }
        related?.takeIf { it.entries.isNotEmpty() }?.let { RelatedTitlesShelf(it, onOpen = single::openRelated) }
    }
}

@Composable
private fun RelatedTitlesShelf(related: RelatedTitles, onOpen: (Entry) -> Unit) {
    val coverType = related.orientation.toGridCoverType()
    val marksSeries = related.entries.any(Entry::singleChapter)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
    ) {
        Text(stringResource(MR.strings.related_entries), role = TextRole.Label)
        OneTabStop {
            LazyRow(
                contentPadding = PaddingValues(horizontal = KatariTheme.spacing.s),
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
            ) {
                items(related.entries, key = Entry::id) { entry ->
                    Box(Modifier.width(coverShelfWidth(CoverSize.default))) {
                        EntryComfortableGridItem(
                            title = entry.displayTitle,
                            coverData = entry.asEntryCover(),
                            coverType = coverType,
                            coverBadgeEnd = {
                                InLibraryBadge(enabled = entry.favorite)
                                SingleOrSeriesBadge(entry, marksSeries = marksSeries)
                            },
                            onClick = { onOpen(entry) },
                            onLongClick = null,
                        )
                    }
                }
            }
        }
    }
}
