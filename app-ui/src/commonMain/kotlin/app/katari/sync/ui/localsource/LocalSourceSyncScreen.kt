package app.katari.sync.ui.localsource

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.control.Switch
import app.katari.sync.client.part.DataGroup
import app.katari.sync.ui.choice.title
import app.katari.sync.ui.guide.SyncGuide
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.GuideButton
import eu.kanade.presentation.more.settings.PreferenceScaffold
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.setting.settingsPageBack
import tachiyomi.i18n.*

/**
 * Syncing the local source, opened from the Sync page: whether it does, which of this device's titles go to the server,
 * and how much of them is there.
 */
class LocalSourceSyncScreen : Screen() {

    @Composable
    override fun Content() {
        val model = metroViewModel<LocalSourceSyncViewModel>()
        val use by model.use.collectAsState()
        val sizes by model.sizes.collectAsState()
        val typesSent by model.typesSent.collectAsState()
        val switchLabel = DataGroup.LOCAL_SOURCE.title()
        PreferenceScaffold(
            titleRes = MR.strings.local_source,
            actions = {
                GuideButton(page = SyncGuide.LOCAL_SOURCE)
                Switch(
                    checked = use.syncs,
                    onCheckedChange = model::setSyncing,
                    modifier = Modifier.semantics { contentDescription = switchLabel },
                )
            },
            onBackPressed = settingsPageBack(),
            itemsProvider = { localSourcePreferences(use, sizes, typesSent, model::sendType) },
        )
    }
}
