package eu.kanade.presentation.more.settings.screen.data.caches

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.media.EntryMediaCacheId
import app.katari.entry.interactions.media.EntryMediaCacheSetting
import app.katari.presentation.kit.control.MultiSegmentedButtons
import app.katari.presentation.kit.list.SettingsRow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Which caches the app clears each time it starts, each on or off on its own. */
@Composable
fun ClearCachesOnLaunchRow(settings: List<EntryMediaCacheSetting>) {
    val cleared = settings.mapNotNullTo(mutableSetOf()) { setting ->
        setting.id.takeIf { setting.autoClearOnLaunch.collectAsState().value }
    }
    val byId = settings.associateBy(EntryMediaCacheSetting::id)
    SettingsRow(
        title = stringResource(MR.strings.clear_caches_on_launch),
        below = {
            MultiSegmentedButtons(
                options = settings.map(EntryMediaCacheSetting::id),
                selected = cleared,
                onToggle = { id: EntryMediaCacheId, on -> byId.getValue(id).autoClearOnLaunch.set(on) },
                label = { id -> stringResource(byId.getValue(id).shortName) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}
