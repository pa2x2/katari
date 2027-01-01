package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.KeyboardArrowRight
import app.katari.icons.materialsymbols.rounded.ContentCopy
import app.katari.icons.materialsymbols.rounded.Search
import app.katari.icons.materialsymbols.roundedfilled.Star
import app.katari.icons.materialsymbols.roundedfilled.Warning
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.LeadTitle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.tachiyomi.source.entry.EntryContentRating
import eu.kanade.tachiyomi.source.entry.EntryRating
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.i18n.text.setApart
import tachiyomi.i18n.text.withNameComma
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The lines heading an entry's page: its title, other names, people, a line of [facts] ending in its source, and its
 * rating beside its age rating. A line it knows nothing for is left out. A merged entry's source is its main title's,
 * followed by how many of its [titleCount] titles are left: all of them after a show its source splits into seasons.
 *
 * @param facts what the entry is in a few words, such as a series' status or a film's length.
 */
@Composable
internal fun EntryHeaderText(
    entry: Entry,
    facts: List<String>,
    sourceName: String,
    isSourceMissing: Boolean,
    contentRating: EntryContentRating?,
    onSourceClick: () -> Unit,
    onOtherNamesClick: () -> Unit,
    onSearch: (String) -> Unit,
    /** Whether the title is too long to be shown whole here. */
    onTitleCut: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    titleCount: Int = 1,
    onTitlesClick: (() -> Unit)? = null,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
        EntryTitle(entry.displayTitle, onSearch, onTitleCut)
        if (entry.otherNames.isNotEmpty()) {
            OtherNamesLink(names = entry.otherNames, onClick = onOtherNamesClick)
        }
        EntryPeople(entry, onSearch)
        FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
            facts.forEach { fact ->
                Text(text = fact.setApart() + " · ", role = TextRole.Body, tone = ContentTone.Secondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                EntrySourceName(
                    name = sourceName,
                    isMissing = isSourceMissing,
                    onClick = onSourceClick,
                    modifier = Modifier.weight(1f, fill = false),
                )
                val moreTitles = if (entry.mergedBySource) titleCount else titleCount - 1
                if (moreTitles > 0 && onTitlesClick != null) MoreTitlesLink(moreTitles, titleCount, onTitlesClick)
            }
        }
        EntryRatings(entry.rating, contentRating)
    }
}

/** The title: a tap searches every source for it, press and hold copies it, and a right-click offers both. */
@Composable
private fun EntryTitle(title: String, onSearch: (String) -> Unit, onCut: (Boolean) -> Unit) {
    if (title.isBlank()) {
        LeadTitle(stringResource(MR.strings.unknown_title))
    } else {
        SearchedName(title, onSearch) { modifier ->
            LeadTitle(title, modifier, onCut)
        }
    }
}

/**
 * The author and artist on one line while they fit, each cut to a line of its own otherwise, since About names them in
 * full. Pressing one searches for them, holding one copies the name, and a right-click offers both.
 */
@Composable
private fun EntryPeople(entry: Entry, onSearch: (String) -> Unit) {
    val people = listOfNotNull(entry.author, entry.artist).filter(String::isNotBlank).distinct()
    if (people.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
        people.forEachIndexed { index, name ->
            SearchedName(name, onSearch) { modifier ->
                Text(
                    text = if (index < people.lastIndex) name.withNameComma() else name,
                    role = TextRole.Body,
                    tone = ContentTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = modifier,
                )
            }
        }
    }
}

@Composable
private fun SearchedName(name: String, onSearch: (String) -> Unit, text: @Composable (Modifier) -> Unit) {
    val textClipboard = LocalAppUiGraph.current.textClipboard
    ContextMenuBox(
        menu = { close ->
            DropdownMenuItem(
                label = stringResource(MR.strings.action_search),
                onClick = {
                    close()
                    onSearch(name)
                },
                icon = MaterialSymbols.Rounded.Search,
            )
            DropdownMenuItem(
                label = stringResource(MR.strings.action_copy),
                onClick = {
                    close()
                    textClipboard.copy(name, name)
                },
                icon = MaterialSymbols.Rounded.ContentCopy,
            )
        },
    ) {
        text(
            Modifier.pressable(
                onClick = { onSearch(name) },
                onLongClick = { textClipboard.copy(name, name) },
                ripple = false,
            ),
        )
    }
}

/** The source the entry comes from; one that [isMissing] is marked, and its tap offers what to do about it. */
@Composable
private fun EntrySourceName(name: String, isMissing: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (isMissing) MissingSourceSign()
        Text(
            text = name,
            modifier = Modifier.pressable(onClick = onClick, ripple = false),
            role = TextRole.Body,
            tone = ContentTone.Secondary,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
        )
    }
}

/** Stands before the name of a source that is missing. */
@Composable
internal fun MissingSourceSign() {
    Icon(
        imageVector = MaterialSymbols.RoundedFilled.Warning,
        contentDescription = null,
        modifier = Modifier
            .padding(end = KatariTheme.spacing.xs)
            .size(KatariTheme.sizes.iconSmall),
        tone = ContentTone.Error,
    )
}

/** What people at the source think of the entry, starred, and the age it is meant for. */
@Composable
private fun EntryRatings(rating: EntryRating?, contentRating: EntryContentRating?) {
    if (rating == null && contentRating == null) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (rating != null) {
            Icon(
                imageVector = MaterialSymbols.RoundedFilled.Star,
                contentDescription = stringResource(MR.strings.rating),
                modifier = Modifier
                    .padding(end = KatariTheme.spacing.xxs)
                    .size(KatariTheme.sizes.iconSmall),
                tone = ContentTone.Secondary,
            )
        }
        Text(
            text = listOfNotNull(rating?.outOfTen(), contentRating?.label()).joinToLine(),
            role = TextRole.Body,
            tone = ContentTone.Secondary,
            maxLines = 1,
        )
    }
}

/** How many titles a merged entry holds besides the one whose source is named before it, opening the list of them. */
@Composable
private fun MoreTitlesLink(moreTitles: Int, titleCount: Int, onClick: () -> Unit) {
    val titles = pluralStringResource(MR.plurals.merge_target_titles, titleCount, titleCount)
    Row(
        modifier = Modifier
            .pressable(onClick = onClick, ripple = false)
            .padding(start = KatariTheme.spacing.xs)
            .clearAndSetSemantics { contentDescription = titles },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = "+$moreTitles", role = TextRole.Body, tone = ContentTone.Primary, maxLines = 1)
        Icon(
            imageVector = MaterialSymbols.AutoMirroredRounded.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(KatariTheme.sizes.iconSmall),
            tone = ContentTone.Primary,
        )
    }
}
