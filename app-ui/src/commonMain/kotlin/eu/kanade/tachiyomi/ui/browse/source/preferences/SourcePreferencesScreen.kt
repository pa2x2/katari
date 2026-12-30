package eu.kanade.tachiyomi.ui.browse.source.preferences

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarTitle
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.theme.TextRole
import app.katari.sync.client.setting.scope.SettingsArea
import app.katari.sync.ui.choice.AreaSyncMark
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.core.util.ifSourcesLoaded
import eu.kanade.presentation.more.settings.PreferenceScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.rememberScreenHostFinish
import eu.kanade.tachiyomi.source.visualName

class SourcePreferencesScreen(val sourceId: Long) : Screen() {

    @Composable
    override fun Content() {
        if (!ifSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val context = currentPlatformContext()
        val navigator = LocalNavigator.currentOrThrow
        val finishHost = rememberScreenHostFinish()
        val graph = LocalAppUiGraph.current
        val sourceManager = remember { graph.sourceManager }
        val host = remember(sourceId) { graph.sourcePreferenceHosts.open(sourceId, context) }
        DisposableEffect(host) {
            onDispose { host?.release() }
        }

        Scaffold(
            topBar = {
                AppBar(
                    titleContent = {
                        AppBarTitle(
                            title = sourceManager.getDisplayInfo(sourceId).visualName(),
                            titleSuffix = { AreaSyncMark(SettingsArea.EXTENSION_SETTINGS, TextRole.ScreenTitle) },
                        )
                    },
                    navigateUp = { if (!navigator.pop()) finishHost() },
                )
            },
        ) { contentPadding ->
            val items = if (host != null) {
                SourcePreferenceFailureMessages(sourceId, host)
                val revision by host.revision.collectAsState()
                remember(host, revision) { sourcePreferenceItems(host.sections()) }
            } else {
                emptyList()
            }
            PreferenceScreen(items = items, contentPadding = contentPadding)
        }
    }
}
