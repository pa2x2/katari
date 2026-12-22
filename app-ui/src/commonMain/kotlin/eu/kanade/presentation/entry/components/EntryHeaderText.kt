package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Brush
import app.katari.icons.materialsymbols.rounded.Person
import app.katari.icons.materialsymbols.roundedfilled.Warning
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.ui.di.LocalAppUiGraph
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** An entry's title heading its page: a tap searches every source for it, press and hold copies it. */
@Composable
internal fun EntryTitle(
    title: String,
    doSearch: (query: String, global: Boolean) -> Unit,
    textAlign: TextAlign? = null,
) {
    val textClipboard = LocalAppUiGraph.current.textClipboard
    Text(
        text = title.ifBlank { stringResource(MR.strings.unknown_title) },
        role = TextRole.DetailTitle,
        modifier = Modifier.pressable(
            onClick = { if (title.isNotBlank()) doSearch(title, true) },
            onLongClick = { if (title.isNotBlank()) textClipboard.copy(title, title) },
            ripple = false,
        ),
        textAlign = textAlign,
    )
}

/** Who made an entry, a line each; without an [author], [unknownAuthor] takes the line, or none does when it is null. */
@Composable
internal fun EntryPeople(
    author: String?,
    artist: String?,
    doSearch: (query: String, global: Boolean) -> Unit,
    unknownAuthor: String? = null,
    textAlign: TextAlign? = null,
) {
    if (author != null) {
        EntryPersonLine(MaterialSymbols.Rounded.Person, author, doSearch, textAlign)
    } else if (unknownAuthor != null) {
        EntryPersonLine(MaterialSymbols.Rounded.Person, unknownAuthor, doSearch = null, textAlign)
    }
    if (!artist.isNullOrBlank() && author != artist) {
        EntryPersonLine(MaterialSymbols.Rounded.Brush, artist, doSearch, textAlign)
    }
}

/** The source an entry comes from; one that [isMissing] is marked, and its tap offers what to do about it. */
@Composable
internal fun EntrySourceName(name: String, isMissing: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (isMissing) {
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
            text = name,
            modifier = Modifier.pressable(onClick = onClick, ripple = false),
            role = TextRole.Body,
            tone = ContentTone.Secondary,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
        )
    }
}

@Composable
private fun EntryPersonLine(
    icon: ImageVector,
    name: String,
    doSearch: ((query: String, global: Boolean) -> Unit)?,
    textAlign: TextAlign?,
) {
    val textClipboard = LocalAppUiGraph.current.textClipboard
    Row(
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(KatariTheme.sizes.iconSmall),
            tone = ContentTone.Secondary,
        )
        Text(
            text = name,
            role = TextRole.Body,
            tone = ContentTone.Secondary,
            modifier = if (doSearch != null) {
                Modifier.pressable(
                    onClick = { doSearch(name, true) },
                    onLongClick = { textClipboard.copy(name, name) },
                    ripple = false,
                )
            } else {
                Modifier
            },
            textAlign = textAlign,
        )
    }
}

internal const val ENTRY_FACTS_SEPARATOR = " • "
