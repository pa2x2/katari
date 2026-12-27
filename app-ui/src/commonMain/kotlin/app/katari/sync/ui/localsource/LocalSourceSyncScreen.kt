package app.katari.sync.ui.localsource

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.control.Switch
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.client.part.DataGroup
import app.katari.sync.ui.choice.title
import app.katari.sync.ui.guide.SyncGuide
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.GuideButton
import eu.kanade.presentation.more.settings.LocalSettingsHighlights
import eu.kanade.presentation.more.settings.PreferenceScaffold
import eu.kanade.presentation.more.settings.SettingsHighlight
import eu.kanade.presentation.more.settings.screen.SettingsDownloadScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.setting.settingsPageBack
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Syncing the local source, opened from the Sync page: whether it does, which of this device's titles go to the server
 * and how much of them is there, and which of the server's files this device keeps.
 */
class LocalSourceSyncScreen : Screen() {

    @Composable
    override fun Content() {
        val model = metroViewModel<LocalSourceSyncViewModel>()
        val use by model.use.collectAsState()
        val sizes by model.sizes.collectAsState()
        val typesSent by model.typesSent.collectAsState()
        val filesHere by model.filesHere.collectAsState()
        val navigator = LocalNavigator.currentOrThrow
        val highlights = LocalSettingsHighlights.current
        val rulesTitle = stringResource(MR.strings.pref_download_new)
        val filesHereActions = remember(model, navigator, highlights, rulesTitle) {
            LocalFilesHereActions(
                freeUpSpace = model::freeUpSpace,
                openDownloadRules = {
                    val page = SettingsDownloadScreen()
                    highlights.request(SettingsHighlight(page, rulesTitle))
                    navigator.push(page)
                },
                keepEverything = model::keepEverything,
            )
        }
        val switchLabel = DataGroup.LOCAL_SOURCE.title()
        PreferenceScaffold(
            titleRes = MR.strings.local_source,
            actions = {
                GuideButton(page = SyncGuide.LOCAL_SOURCE)
                Switch(
                    checked = use.syncs,
                    onCheckedChange = model::setSyncing,
                    // As far from the edge as the icon of a button, which has this much around it
                    modifier = Modifier
                        .padding(end = KatariTheme.spacing.m)
                        .semantics { contentDescription = switchLabel },
                )
            },
            onBackPressed = settingsPageBack(),
            itemsProvider = {
                localSourcePreferences(use, sizes, typesSent, model::sendType, filesHere, filesHereActions)
            },
        )
    }
}
