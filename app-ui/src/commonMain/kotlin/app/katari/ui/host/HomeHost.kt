package app.katari.ui.host

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import app.katari.core.platform.currentPlatformContext
import app.katari.model.compute.ui.ModelGpuCrashMessage
import app.katari.profiles.core.ProfileStartupSnapshot
import app.katari.profiles.lock.ProfileGate
import app.katari.sync.ui.arrival.ArrivedSettingsScreen
import app.katari.sync.ui.arrival.SettingArrivalNotices
import app.katari.sync.ui.notice.SyncStopMessages
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.NavigatorDisposeBehavior
import eu.kanade.presentation.more.AppMigratingScreen
import eu.kanade.tachiyomi.ui.base.migration.rememberAppMigrating
import eu.kanade.tachiyomi.ui.home.HomeContentReadiness
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.home.LocalHomeContentReadiness
import eu.kanade.tachiyomi.ui.home.navigation.openSync
import eu.kanade.tachiyomi.ui.main.AppStateBannerState
import eu.kanade.tachiyomi.ui.main.HomeNavigatorContent
import eu.kanade.tachiyomi.ui.main.OnboardingOnFirstStart
import eu.kanade.tachiyomi.ui.main.destination.HomeDestinations
import eu.kanade.tachiyomi.ui.main.rememberAppStateBannerState
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import kotlinx.coroutines.CoroutineScope

/**
 * The home screen as a window of each platform hosts it. While app-upgrade or database migrations run, the app
 * migrating screen shows instead. Then comes the profile gate, and once it has opened a profile, the window's root navigator
 * around [HomeScreen], one per profile, with onboarding over it on the first start.
 *
 * Each time the navigator starts, [onNavigator] gets it, and it opens what [HomeDestinations] kept waiting for it. On
 * the app's launch, which [launchState] keeps track of, [AppLaunch] runs next, with [launchScope] for its background
 * work. [onReady] is called after that, while the migrating screen or the profile picker shows, and once the home's
 * first tab has content.
 *
 * @param startup what the host loaded before the window opened, so its first frame is the home's; null where the host
 * has something else to show until [onReady].
 * @param systemBars colours the platform's own bars around the home after the banners it shows.
 * @param overlay drawn over the screens, such as a scrim behind a see-through system navigation bar.
 * @param navigatorContent the platform's additions for the navigator, such as prompts over its screens.
 */
@HostEntryPoint
@Composable
fun HomeHost(
    launchState: HomeLaunchState,
    launchScope: CoroutineScope,
    onReady: () -> Unit = {},
    startup: ProfileStartupSnapshot? = null,
    onNavigator: (Navigator) -> Unit = {},
    systemBars: @Composable (AppStateBannerState) -> Unit = {},
    overlay: @Composable BoxScope.() -> Unit = {},
    navigatorContent: @Composable (Navigator) -> Unit = {},
    offersOnboarding: Boolean = true,
) {
    val currentOnReady by rememberUpdatedState(onReady)
    val currentOnNavigator by rememberUpdatedState(onNavigator)
    if (rememberAppMigrating()) {
        AppMigratingScreen()
        // Android lifts its splash screen, so the reason for the wait shows
        LaunchedEffect(Unit) { currentOnReady() }
        return
    }

    val graph = LocalAppUiGraph.current
    val banners = rememberAppStateBannerState()
    val readiness = remember { HomeContentReadiness { currentOnReady() } }
    val context = currentPlatformContext()
    systemBars(banners)
    ProfileGate(launchState, startup, onReady = { currentOnReady() }) {
        val activeProfile by graph.profileManager.activeProfile.collectAsState()
        val activeProfileId = activeProfile?.id ?: graph.profileManager.activeProfileId
        CompositionLocalProvider(LocalHomeContentReadiness provides readiness) {
            Navigator(
                screen = HomeScreen,
                key = "MainNavigator:$activeProfileId",
                disposeBehavior = NavigatorDisposeBehavior(
                    disposeNestedNavigators = false,
                    disposeSteps = true,
                ),
            ) { navigator ->
                // Voyager keeps the navigator across a key change, so a profile switch restarts this to open the
                // destination that asked for the switch.
                LaunchedEffect(navigator, activeProfileId) {
                    val isLaunch = !launchState.isCompleted
                    launchState.isCompleted = true
                    currentOnNavigator(navigator)
                    graph.homeDestinations.homeStarted(navigator, context, isLaunch)
                    if (isLaunch) graph.appLaunch.run(launchScope)
                    currentOnReady()
                }
                DisposableEffect(navigator) {
                    onDispose { graph.homeDestinations.homeEnded(navigator) }
                }
                HomeNavigatorContent(navigator = navigator, banners = banners, overlay = overlay)
                SyncStopMessages(onOpen = { navigator.openSync() })
                ModelGpuCrashMessage()
                SettingArrivalNotices(onOpenAll = { navigator.push(SettingsScreen(ArrivedSettingsScreen())) })
                navigatorContent(navigator)
                if (offersOnboarding) OnboardingOnFirstStart()
            }
        }
    }
}
