package eu.kanade.tachiyomi.ui.deeplink

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.TravelExplore
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.EmptyScreenAction
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Says that no source opens links to [site], with a way to look for the link in all of them. */
@Composable
internal fun NoSourceForSite(site: String, onSearchAllSources: () -> Unit, modifier: Modifier = Modifier) {
    EmptyScreen(
        message = stringResource(MR.strings.no_source_for_site, site),
        modifier = modifier,
        reason = EmptyReason.NoMatch,
        actions = listOf(
            EmptyScreenAction(
                stringRes = MR.strings.action_search_all_sources,
                icon = MaterialSymbols.Rounded.TravelExplore,
                onClick = onSearchAllSources,
            ),
        ),
    )
}
