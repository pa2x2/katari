package app.katari.desktop.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.window.ApplicationScope
import app.katari.desktop.application.DesktopAppVariant
import app.katari.desktop.application.instance.InstanceRequest
import app.katari.desktop.di.DesktopGraph
import app.katari.desktop.display.size.InterfaceSizePanelHost
import app.katari.desktop.display.size.InterfaceSizeShortcuts
import app.katari.desktop.extension.dialog.ExtensionDialogsHost
import app.katari.desktop.presence.ReportsPresence
import app.katari.desktop.security.signin.SignInPromptHost
import app.katari.desktop.work.WorkCloseGuardDialog
import app.katari.presentation.kit.pointer.LocalAppPointerPresence
import app.katari.presentation.kit.pointer.LocalWindowTouchpadPinches
import app.katari.presentation.kit.window.LocalScreenTitles
import app.katari.presentation.kit.window.ScreenTitles
import app.katari.ui.host.AppUiRoot
import cafe.adriel.voyager.core.lifecycle.LocalNavigatorScreenLifecycleProvider
import eu.kanade.tachiyomi.ui.base.lifecycle.DesktopScreenLifecycleOwner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn
import tachiyomi.i18n.MR
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The app's window: back where it was last time, titled with the app's name and the open screen's title unless the
 * profile is locked, brought forward when the app is launched again and opening what that launch opens, and hidden when
 * it closes while the app's icon shows in the tray ([app.katari.desktop.tray.AppTray]), which brings it back and quits
 * the app. Where no tray shows the icon, closing it closes the app, after asking while background work runs (see
 * [app.katari.desktop.work.WorkCloseGuard]). [content] gets what [AppWindowFrame] gives every window of the app, and
 * around it what only the app's own window has: a lifecycle and ViewModel store for each screen its navigators show, as
 * Voyager gives them on Android, the window's screen titles, which the screens' app bars report to, whether the mouse is
 * over the app, which the player's controls leave with, and the touchpad pinches over the window, which the player zooms
 * its picture with. While it is open, extensions find the activity that stands for it in the foreground
 * ([app.katari.extension.runtime.jvm.application.WindowActivity]), and the dialogs they show over that activity open in it.
 * The app is open for as long as it is, minimized or hidden in the tray included, which keeps sync's live channel open
 * ([ReportsOpen]); its focus is the app's front, which the rest of sync follows ([ReportsForeground]); and whether it is
 * minimized or hidden counts toward the user being away, which locks the open profile again ([ReportsPresence]).
 */
@Composable
fun ApplicationScope.KatariWindow(
    graph: DesktopGraph,
    laterLaunches: Flow<InstanceRequest>,
    content: @Composable () -> Unit,
) {
    val state = rememberOpeningWindowState(graph.windowPreferences)
    SavesWindowState(state, graph.windowPreferences)
    val screenTitles = remember { ScreenTitles() }
    val appName = DesktopAppVariant.current.displayName
    // A locked profile's screen stays out of the title, which the taskbar and window switcher show
    val profileLocked by graph.activeProfileLock.isHeld.collectAsState()
    val screenTitle = screenTitles.current.takeUnless { profileLocked }
    val requestQuit = { graph.workCloseGuard.requestQuit(::exitApplication) }
    val hidden by graph.mainWindowVisibility.isHidden.collectAsState()
    val inTray by graph.appTray.isShown.collectAsState()
    AppWindowFrame(
        graph = graph,
        state = state,
        title = screenTitle?.let { listOf(appName, it).joinToLine(" — ") } ?: appName,
        onCloseWindow = { if (inTray) graph.mainWindowVisibility.hide() else requestQuit() },
        onQuit = requestQuit,
        uiRoot = { AppUiRoot(graph, it) },
        visible = !hidden,
        connections = { ConnectsWindow(graph, it, laterLaunches, onQuit = requestQuit) },
    ) { platformContext ->
        AppWindowContent(graph, platformContext, screenTitles, onConfirmedQuit = ::exitApplication, content = content)
    }
}

/** Tells the rest of the app of its window, and has the window answer what the app asks of it. */
@Composable
private fun ConnectsWindow(
    graph: DesktopGraph,
    platformContext: WindowPlatformContext,
    laterLaunches: Flow<InstanceRequest>,
    onQuit: () -> Unit,
) {
    val window = platformContext.window
    DisposableEffect(platformContext) {
        graph.openWindow.context = platformContext
        onDispose {
            if (graph.openWindow.context === platformContext) graph.openWindow.context = null
        }
    }
    DisposableEffect(graph.windowActivity) {
        graph.windowActivity.onWindowOpened()
        onDispose { graph.windowActivity.onWindowClosed() }
    }
    ReportsOpen(graph)
    ReportsForeground(window, graph)
    ReportsPresence(window, graph.windowAnimePlayer, graph.desktopAppPresence)
    AnswerLaterLaunches(laterLaunches, graph.mainWindowVisibility, graph.homeDestinations)
    AnswerTrayRequests(graph.appTray, graph.mainWindowVisibility, graph.workCloseGuard, onQuit = onQuit)
    ReturnsFromTray(graph)
}

@Composable
private fun AppWindowContent(
    graph: DesktopGraph,
    platformContext: WindowPlatformContext,
    screenTitles: ScreenTitles,
    onConfirmedQuit: () -> Unit,
    content: @Composable () -> Unit,
) {
    val pointerPresence = remember { AwtAppPointerPresence() }
    DisposableEffect(pointerPresence) {
        onDispose(pointerPresence::close)
    }
    val scope = rememberCoroutineScope()
    val touchpadPinches = remember(platformContext) {
        graph.displayBackend.touchpadPinches(platformContext.window)?.shareIn(scope, SharingStarted.WhileSubscribed())
    }
    CompositionLocalProvider(
        LocalNavigatorScreenLifecycleProvider provides DesktopScreenLifecycleOwner,
        LocalScreenTitles provides screenTitles,
        LocalAppPointerPresence provides pointerPresence,
        LocalWindowTouchpadPinches provides touchpadPinches,
    ) {
        InterfaceSizeShortcuts(graph.interfaceSizePreferences)
        InterfaceSizePanelHost(graph.interfaceSizePanel) { content() }
        ExtensionDialogsHost(graph.windowExtensionDialogs)
        SignInPromptHost(graph.signInPrompts, graph.systemSignIn, graph.appPresence)
        WorkCloseGuardDialog(graph.workCloseGuard, quit = onConfirmedQuit)
    }
}
