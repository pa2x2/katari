package app.katari.desktop.window

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import app.katari.core.platform.LocalPlatformContext
import app.katari.desktop.application.icon.AppIcon
import app.katari.desktop.di.DesktopGraph
import app.katari.desktop.display.size.ProvideInterfaceDensity
import app.katari.presentation.kit.feedback.AppMessagesHost
import app.katari.presentation.kit.files.LocalSystemFileChooser
import app.katari.presentation.kit.shortcut.KeyboardShortcutRegistry
import app.katari.presentation.kit.shortcut.KeyboardShortcutsHost
import app.katari.presentation.kit.window.LocalWindowFullScreen

/**
 * What the app's window ([KatariWindow]) and the crash screen's ([app.katari.desktop.crash.CrashReportWindow]) have in
 * common: a window framed by the desktop, opened at [state] and carrying the app's icon, whose [content] gets what
 * [uiRoot], the shared root of its screens, gives on every platform, the window as platform context, the desktop's file
 * chooser, which the screens' document pickers open, the app's messages, the window's shortcuts and full screen,
 * scrolling that follows a touchpad's fingers ([ScrollsPrecisely]) and the density of the session's scale and the
 * interface size.
 *
 * [connections] tie the window to the rest of the app. They run from the moment the window opens, hidden in the tray too:
 * [uiRoot] holds its content back until the window has a size, which a window that was never shown doesn't.
 *
 * It reads from [graph] only what draws the window. The crash screen runs beside other processes of the app, so nothing
 * here may build what loads extensions, resumes work or writes the app's files; that belongs in [KatariWindow].
 */
@Composable
internal fun ApplicationScope.AppWindowFrame(
    graph: DesktopGraph,
    state: WindowState,
    title: String,
    onCloseWindow: () -> Unit,
    onQuit: () -> Unit,
    uiRoot: @Composable (content: @Composable () -> Unit) -> Unit,
    visible: Boolean = true,
    connections: @Composable (WindowPlatformContext) -> Unit = {},
    content: @Composable (WindowPlatformContext) -> Unit,
) {
    val opening = remember(state) { OpeningBounds(state) }
    val shortcuts = remember { KeyboardShortcutRegistry() }
    val icon = remember { AppIcon.painter() }
    Window(
        onCloseRequest = onCloseWindow,
        state = state,
        visible = visible,
        title = title,
        icon = icon,
        onKeyEvent = shortcuts::onKeyEvent,
    ) {
        val platformContext = remember(window) { WindowPlatformContext(window) }
        val fullScreen = remember(state) { PlacementFullScreen(state) }
        OpensAtBounds(window, state, opening)
        RestoresFloatingBounds(window, state, graph.windowPreferences)
        LeavesFullScreenToMaximized(window, state)
        ScrollsPrecisely(window, graph.displayBackend)
        connections(platformContext)
        CompositionLocalProvider(
            LocalPlatformContext provides platformContext,
            LocalWindowFullScreen provides fullScreen,
            LocalSystemFileChooser provides graph.systemFileChooser,
        ) {
            ProvideInterfaceDensity(graph.sessionScale, graph.interfaceSizePreferences) {
                uiRoot {
                    // Around the profile gate too, so a message reaches its picker before a profile opens
                    AppMessagesHost(graph.appMessages) {
                        KeyboardShortcutsHost(shortcuts) {
                            val backInput = rememberWindowBackInput()
                            WindowShortcuts(
                                fullScreen = fullScreen,
                                backInput = backInput,
                                onCloseWindow = onCloseWindow,
                                onQuit = onQuit,
                            )
                            Box(modifier = Modifier.fillMaxSize().mouseBackButtonGoesBack(shortcuts, backInput)) {
                                content(platformContext)
                            }
                        }
                    }
                }
            }
        }
    }
}
