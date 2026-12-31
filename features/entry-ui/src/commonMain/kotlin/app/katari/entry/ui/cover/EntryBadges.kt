package app.katari.entry.ui.cover

import androidx.compose.runtime.Composable
import app.katari.entry.ui.length.text
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.CollectionsBookmark
import app.katari.icons.materialsymbols.rounded.Stacks
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun InLibraryBadge(enabled: Boolean) {
    if (enabled) {
        Badge(
            icon = MaterialSymbols.Rounded.CollectionsBookmark,
            contentDescription = stringResource(MR.strings.in_library),
        )
    }
}

/**
 * Tells a title that is always one chapter from a series: how long it is, as far as its source says and unless shown
 * elsewhere ([showsLength]), or that it is a series where the list has both ([marksSeries]).
 */
@Composable
fun SingleOrSeriesBadge(entry: Entry, marksSeries: Boolean, showsLength: Boolean = true) {
    if (entry.singleChapter) {
        if (showsLength) LengthBadge(entry)
    } else if (marksSeries) {
        Badge(
            icon = MaterialSymbols.Rounded.Stacks,
            contentDescription = stringResource(MR.strings.badge_series),
            tone = BadgeTone.Neutral,
        )
    }
}

/** How long a title is that is always one chapter, as far as its source says. */
@Composable
fun LengthBadge(entry: Entry) {
    entry.length?.let { Badge(text = it.text(), tone = BadgeTone.Neutral) }
}
