package app.katari.ui.host

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.core.platform.link.LinkOpener
import app.katari.entry.ui.cover.CoverInsides
import app.katari.entry.ui.cover.LocalCoverInsides
import app.katari.entry.ui.source.LocalSourceFixing
import app.katari.presentation.kit.content.ProvideTextRole
import app.katari.presentation.kit.feedback.LocalAppMessages
import app.katari.presentation.kit.focus.KeyboardFocusHost
import app.katari.presentation.kit.surface.ContentOn
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalKatariThemeGraph
import app.katari.presentation.kit.theme.TextRole
import app.katari.sync.ui.choice.ProvideSettingSyncMarks
import app.katari.ui.di.AppUiGraph
import app.katari.ui.di.LocalAppUiGraph
import app.katari.ui.link.WebsiteLinks
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import eu.kanade.presentation.util.LocalCurrentDate
import eu.kanade.presentation.util.rememberCurrentDate
import eu.kanade.tachiyomi.ui.browse.source.fix.AppSourceFixing
import tachiyomi.presentation.core.util.collectAsState

/**
 * What every composition of the app's screens is given, on every platform: what [CrashUiRoot] gives, the sync marks of
 * settings rows, the way to what a source needs of the person, and what covers have inside. The host provides around it
 * only what its platform alone has, such as a desktop window's platform context and density; the build fails when a host
 * provides one of these itself.
 */
@HostEntryPoint
@Composable
fun AppUiRoot(graph: AppUiGraph, content: @Composable () -> Unit) {
    val sourceFixing = remember(graph) { AppSourceFixing(graph.webViewDestination, graph.sourcePreferencesDestination) }
    // Built once a cover is rested on, as a reader's or player's window may show none
    val coverInsides = remember(graph) { CoverInsides { graph.coverInsides.of(it) } }
    val coversOpen by graph.uiPreferences.openingCovers.collectAsState()
    CrashUiRoot(graph) {
        CompositionLocalProvider(
            LocalSourceFixing provides sourceFixing,
            LocalCoverInsides provides coverInsides.takeIf { coversOpen },
        ) { ProvideSettingSyncMarks(content) }
    }
}

/**
 * What the crash screen is given, on every platform: [graph] and its ViewModels, the theme read from it, links opened
 * through [LinkOpener], whose failures show as a message instead of throwing as Compose's own handler does, the app's
 * messages, today's date, the theme with the base surface and text role, and moving through it all from the keyboard.
 * The crash screen has a process of its own beside the app's, so nothing here may build what loads extensions or
 * resumes work, as sync's status does.
 */
@HostEntryPoint
@Composable
fun CrashUiRoot(graph: AppUiGraph, content: @Composable () -> Unit) {
    val platformContext = currentPlatformContext()
    val uriHandler =
        remember(graph, platformContext) { LinkOpenerUriHandler(graph.linkOpener, graph.websiteLinks, platformContext) }
    CompositionLocalProvider(
        LocalAppUiGraph provides graph,
        LocalMetroViewModelFactory provides graph.viewModelFactory,
        LocalKatariThemeGraph provides graph,
        LocalUriHandler provides uriHandler,
        LocalAppMessages provides graph.appMessages,
        LocalCurrentDate provides rememberCurrentDate(),
    ) {
        KatariTheme {
            ContentOn(SurfaceContainer.Background) {
                ProvideTextRole(TextRole.Supporting) { KeyboardFocusHost(content) }
            }
        }
    }
}

private class LinkOpenerUriHandler(
    private val linkOpener: LinkOpener,
    private val websiteLinks: WebsiteLinks,
    private val context: PlatformContext,
) : UriHandler {
    override fun openUri(uri: String) {
        linkOpener.open(context, websiteLinks.inAppLanguage(uri))
    }
}
