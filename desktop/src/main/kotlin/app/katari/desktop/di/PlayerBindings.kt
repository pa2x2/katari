package app.katari.desktop.di

import app.katari.core.common.platform.DesktopOperatingSystem
import app.katari.core.common.platform.LinuxApi
import app.katari.core.metro.AppCoroutineScope
import app.katari.desktop.player.mediacontrols.MprisAnimePlayerMediaControls
import app.katari.desktop.player.mediacontrols.PlayerArtworkFiles
import app.katari.desktop.player.pictureinpicture.ComposePictureInPictureWindow
import app.katari.desktop.storage.DesktopDirectories
import app.katari.desktop.window.MainWindowVisibility
import app.katari.desktop.window.WindowPlatformContext
import app.katari.desktop.window.WindowPreferences
import app.katari.entry.interactions.player.AnimePlayer
import app.katari.entry.interactions.player.AnimePlayerDestination
import app.katari.entry.interactions.player.AnimePlayerMediaControls
import app.katari.entry.interactions.player.AnimePlayerPictureInPictureWindow
import app.katari.profiles.lock.ActiveProfileLock
import app.katari.ui.viewer.player.AnimePlayerScreens
import coil3.ImageLoader
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.ui.webview.WebViewDestination
import kotlinx.coroutines.CoroutineScope

@BindingContainer
object PlayerBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun animePlayerScreens(
        player: AnimePlayer,
        webView: WebViewDestination,
        lock: ActiveProfileLock,
        @AppCoroutineScope scope: CoroutineScope,
        mainWindow: MainWindowVisibility,
    ): AnimePlayerScreens = AnimePlayerScreens(
        player = player,
        webView = webView,
        lock = lock,
        scope = scope,
        windowHidden = mainWindow.isHidden,
        bringWindowForward = { mainWindow.bringForward(activationToken = null) },
        navigatorOf = { context ->
            checkNotNull((context as? WindowPlatformContext)?.navigator) {
                "The player opens only from a window that shows the app's screens"
            }
        },
    )

    @Provides
    fun animePlayerDestination(player: AnimePlayerScreens): AnimePlayerDestination = player

    @Provides
    @SingleIn(AppScope::class)
    fun pictureInPictureWindow(preferences: WindowPreferences): AnimePlayerPictureInPictureWindow =
        ComposePictureInPictureWindow(preferences)

    @Provides
    @SingleIn(AppScope::class)
    @OptIn(LinuxApi::class)
    fun mediaControls(
        operatingSystem: DesktopOperatingSystem,
        imageLoader: ImageLoader,
        directories: DesktopDirectories,
        @AppCoroutineScope scope: CoroutineScope,
    ): AnimePlayerMediaControls = when (operatingSystem) {
        DesktopOperatingSystem.LINUX -> MprisAnimePlayerMediaControls(
            PlayerArtworkFiles(imageLoader, directories, scope),
        )
    }
}
