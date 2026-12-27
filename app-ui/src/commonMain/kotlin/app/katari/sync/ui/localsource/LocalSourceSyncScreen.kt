package app.katari.sync.ui.localsource

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import eu.kanade.tachiyomi.source.entry.EntryType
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
        val onServer by model.onServer.collectAsState()
        var stopping by rememberSaveable { mutableStateOf<EntryType?>(null) }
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
                localSourcePreferences(
                    use = use,
                    sizes = sizes,
                    typesSent = typesSent,
                    onServer = onServer,
                    onSendType = { type, sends ->
                        when {
                            sends -> model.sendType(type)
                            onServer[type]?.following.isNullOrEmpty() -> model.stopSendingType(type, takesOff = false)
                            else -> stopping = type
                        }
                    },
                    filesHere = filesHere,
                    filesHereActions = filesHereActions,
                )
            },
        )
        stopping?.let { type ->
            StopSendingDialog(
                type = type,
                onServer = onServer[type],
                onStop = { takesOff ->
                    stopping = null
                    model.stopSendingType(type, takesOff)
                },
                onDismissRequest = { stopping = null },
            )
        }
    }
}
