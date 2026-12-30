package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun CatalogTypeBadge(entryType: EntryType, modifier: Modifier = Modifier) {
    val presentation = entryType.entryTypePresentation()
    Badge(
        icon = presentation.badgeIcon,
        contentDescription = stringResource(presentation.displayNameLabel),
        modifier = modifier,
        tone = BadgeTone.Neutral,
    )
}
