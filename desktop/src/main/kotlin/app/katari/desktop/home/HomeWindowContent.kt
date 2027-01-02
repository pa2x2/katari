package app.katari.desktop.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.core.platform.currentPlatformContext
import app.katari.desktop.window.WindowPlatformContext
import app.katari.profiles.core.ProfileStartupSnapshot
import app.katari.ui.host.HomeHost
import app.katari.ui.host.HomeLaunchState
import cafe.adriel.voyager.navigator.Navigator

/**
 * The window's content: the home, with [startup] what the app loaded before the window opened. The window shows from
 * its first frame, with no splash screen to lift. The home's navigator becomes the window's, for screens opened from
 * outside one. [navigatorContent] goes over the home's screens, such as prompts and the player.
 */
@Composable
fun HomeWindowContent(startup: ProfileStartupSnapshot, navigatorContent: @Composable (Navigator) -> Unit) {
    val window = currentPlatformContext() as? WindowPlatformContext
    HomeHost(
        launchState = remember { HomeLaunchState() },
        launchScope = rememberCoroutineScope(),
        startup = startup,
        onNavigator = { window?.navigator = it },
        navigatorContent = navigatorContent,
    )
}
