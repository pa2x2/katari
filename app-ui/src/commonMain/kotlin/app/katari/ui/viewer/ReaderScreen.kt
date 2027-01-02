package app.katari.ui.viewer

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.viewer.window.ViewerNavigation
import app.katari.presentation.kit.navigation.FullWindowContent
import app.katari.telemetry.NamedScreen
import app.katari.ui.telemetry.ReportEntryType
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.webview.WebViewDestination

/**
 * A reader's place in the window's navigation: the dock steps aside, back leaves it, and screens it opens go over it.
 * It holds its [reader], so it is for navigation that is never restored from saved state.
 */
internal class ReaderScreen(
    override val shownScreenName: String,
    private val type: EntryType,
    private val webView: WebViewDestination,
    private val reader: @Composable (ViewerNavigation) -> Unit,
) : Screen(), NamedScreen, ViewerScreen {
    @Composable
    override fun Content() {
        ReportEntryType(this, type)
        val navigator = LocalNavigator.currentOrThrow
        val navigation = remember(navigator) {
            ScreenViewerNavigation(navigator, webView) { if (navigator.lastItem === this) navigator.pop() }
        }
        FullWindowContent(Modifier.fillMaxSize()) { reader(navigation) }
    }
}
