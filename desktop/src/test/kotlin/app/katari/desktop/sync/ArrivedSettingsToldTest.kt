package app.katari.desktop.sync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.use
import app.katari.core.platform.LocalPlatformContext
import app.katari.core.platform.PlatformContext
import app.katari.desktop.di.createDesktopGraph
import app.katari.desktop.storage.TemporaryDesktopDirectories
import app.katari.desktop.system.desktopSystem
import app.katari.presentation.kit.files.LocalSystemFileChooser
import app.katari.sync.client.setting.scope.PreferenceScopes
import app.katari.sync.ui.arrival.untoldSettings
import app.katari.ui.host.AppUiRoot
import cafe.adriel.voyager.core.lifecycle.LocalNavigatorScreenLifecycleProvider
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.base.lifecycle.AppScreenLifecycleOwner
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class ArrivedSettingsToldTest {

    @TempDir
    lateinit var directory: Path

    // A synced setting added without a Settings row, a named setting or a menu reaches Changed on other devices as its
    // area's name alone, saying nothing of what changed, as the default subtitle look's six settings once did. Only the
    // Settings screens composed with the app's graph know which settings their rows show.
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `Changed on other devices names every synced setting and tells what changed in it`() {
        // The test's thread stands for the main thread, as the screens' lifecycles expect to run on it
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val graph = createDesktopGraph(desktopSystem(), TemporaryDesktopDirectories(directory))
        var untold: List<String>? = null
        val screen = AskingScreen { untold = untoldSettings(PreferenceScopes.syncedKeys) }
        ImageComposeScene(width = 1, height = 1) {
            // What the app's window provides around its screens, which Settings screens read
            CompositionLocalProvider(
                LocalNavigatorScreenLifecycleProvider provides AppScreenLifecycleOwner,
                LocalPlatformContext provides object : PlatformContext() {},
                LocalSystemFileChooser provides graph.systemFileChooser,
            ) {
                AppUiRoot(graph) { Navigator(screen) }
            }
        }.use { it.render() }

        Dispatchers.resetMain()

        untold shouldBe emptyList()
    }

    private class AskingScreen(private val ask: @Composable () -> Unit) : Screen() {
        @Composable
        override fun Content() = ask()
    }
}
