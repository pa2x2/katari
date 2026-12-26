package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Cloud
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import app.katari.ui.di.LocalAppUiGraph
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.server.LocalTitleKey

/** Marks a title of Local source that is only on the sync server, as new until its list was left once. */
@Composable
internal fun LocalTitleBadge(entry: Entry) {
    if (entry.source != LOCAL_SOURCE_ID) return
    val graph = LocalAppUiGraph.current
    val titles by graph.localTitlePlaces.changes.collectAsState(graph.localTitlePlaces.titles)
    val place = titles[LocalTitleKey(entry.type, entry.url)]?.takeUnless { it.hasFolderHere } ?: return
    val seenAt = remember { graph.globalSourcePreferences.localTitlesSeenAt.get() }
    if (seenAt > 0 && place.heardAt > seenAt) {
        Badge(text = stringResource(MR.strings.label_new), tone = BadgeTone.Tertiary)
    } else {
        Badge(
            icon = MaterialSymbols.Rounded.Cloud,
            contentDescription = stringResource(MR.strings.place_on_server),
        )
    }
}
