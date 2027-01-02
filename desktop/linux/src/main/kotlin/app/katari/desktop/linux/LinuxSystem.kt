package app.katari.desktop.linux

import app.katari.core.platform.link.LinkOpener
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.power.PowerSource
import app.katari.core.platform.power.ScreenIdleInhibitor
import app.katari.desktop.application.DesktopAppVariant
import app.katari.desktop.application.installation.AppInstallation
import app.katari.desktop.application.instance.SingleInstance
import app.katari.desktop.autostart.DesktopLoginStart
import app.katari.desktop.display.backend.DisplayBackend
import app.katari.desktop.display.scroll.natural.TouchpadPreferences
import app.katari.desktop.display.size.SessionScale
import app.katari.desktop.linux.appearance.LinuxAppearance
import app.katari.desktop.linux.application.installation.LinuxAppInstallation
import app.katari.desktop.linux.application.instance.LinuxSingleInstance
import app.katari.desktop.linux.autostart.XdgAutostart
import app.katari.desktop.linux.display.backend.LinuxDisplayBackend
import app.katari.desktop.linux.display.size.XftSessionScale
import app.katari.desktop.linux.filechooser.portal.PortalFileChooser
import app.katari.desktop.linux.link.XdgLinkOpener
import app.katari.desktop.linux.mpv.LinuxMpvSystem
import app.katari.desktop.linux.network.LinuxCertificateAuthorities
import app.katari.desktop.linux.network.PortalNetworkConnectivity
import app.katari.desktop.linux.notification.freedesktop.DbusNotificationServer
import app.katari.desktop.linux.notification.freedesktop.FreedesktopNotifications
import app.katari.desktop.linux.notification.freedesktop.NotificationIconFile
import app.katari.desktop.linux.notification.freedesktop.ShownNotificationsRecord
import app.katari.desktop.linux.player.mediacontrols.MprisAnimePlayerMediaControls
import app.katari.desktop.linux.player.mediacontrols.PlayerArtworkFiles
import app.katari.desktop.linux.power.PortalScreenIdleInhibitor
import app.katari.desktop.linux.power.UPowerPowerSource
import app.katari.desktop.linux.presence.FreedesktopScreenLock
import app.katari.desktop.linux.process.lowPriorityCommand
import app.katari.desktop.linux.process.useCNumberFormat
import app.katari.desktop.linux.secrets.SecretServiceStore
import app.katari.desktop.linux.security.pam.PamSignInCheck
import app.katari.desktop.linux.storage.UdevDiskLabels
import app.katari.desktop.linux.storage.XdgDesktopDirectories
import app.katari.desktop.linux.system.systemdMachineId
import app.katari.desktop.linux.telemetry.LinuxSession
import app.katari.desktop.linux.time.BootTimeClock
import app.katari.desktop.linux.tray.StatusNotifierItem
import app.katari.desktop.notification.SystemNotifications
import app.katari.desktop.presence.ScreenLock
import app.katari.desktop.security.signin.SystemSignInCheck
import app.katari.desktop.storage.DesktopDirectories
import app.katari.desktop.storage.DiskLabels
import app.katari.desktop.system.DesktopSystem
import app.katari.desktop.system.SystemAppearance
import app.katari.desktop.tray.DesktopTray
import app.katari.entry.interactions.player.AnimePlayerMediaControls
import app.katari.presentation.kit.feedback.AppMessages
import app.katari.presentation.kit.files.SystemFileChooser
import app.katari.translation.provider.server.SecretStore
import app.katari.tts.provider.speechdispatcher.SpeechDispatcherContribution
import app.katari.tts.spi.contribution.TtsEngineContribution
import app.katari.tts.spi.contribution.TtsProviderContribution
import app.katari.ui.automaticcheck.SleepCountingClock
import app.katari.video.engine.mpv.system.MpvSystem
import coil3.ImageLoader
import eu.kanade.tachiyomi.network.tls.SystemCertificateAuthorities
import kotlinx.coroutines.CoroutineScope
import tachiyomi.core.common.Constants
import java.nio.file.Path

/**
 * Linux, for every desktop that runs on it: through what they share rather than one desktop's own, so each part falls
 * back where a desktop has no such service.
 */
class LinuxSystem : DesktopSystem {
    override val name = "Linux"

    override fun prepareProcess() = useCNumberFormat()

    private val xdgDirectories = XdgDesktopDirectories(DesktopAppVariant.current.directoryName)

    override val directories: DesktopDirectories = xdgDirectories

    override fun installation(): AppInstallation = LinuxAppInstallation()

    override val downloadPage = "${Constants.URL_WEBSITE}download/#linux"

    override fun singleInstance(directories: DesktopDirectories): SingleInstance =
        LinuxSingleInstance(directories.runtime, System.getenv())

    override fun signInCheck(): SystemSignInCheck = PamSignInCheck()

    override fun machineId(): String? = systemdMachineId()

    override fun sleepCountingClock(): SleepCountingClock = BootTimeClock()

    override fun backgroundCommand(command: List<String>): List<String> = lowPriorityCommand(command)

    override fun telemetryProperties(): Map<String, String> = LinuxSession.read().properties

    override fun certificateAuthorities(): SystemCertificateAuthorities = LinuxCertificateAuthorities()

    override fun networkConnectivity(scope: CoroutineScope): NetworkConnectivity = PortalNetworkConnectivity(scope)

    override fun powerSource(scope: CoroutineScope): PowerSource = UPowerPowerSource(scope)

    override fun screenIdleInhibitor(): ScreenIdleInhibitor = PortalScreenIdleInhibitor()

    override fun screenLock(scope: CoroutineScope): ScreenLock = FreedesktopScreenLock(scope)

    override fun linkOpener(messages: AppMessages): LinkOpener = XdgLinkOpener(messages)

    override fun fileChooser(fallback: SystemFileChooser): SystemFileChooser = PortalFileChooser(fallback)

    override fun notifications(
        runtimeDirectory: Path,
        listener: SystemNotifications.Listener,
    ): SystemNotifications = FreedesktopNotifications(
        DesktopAppVariant.current.displayName,
        DesktopAppVariant.current.applicationId,
        NotificationIconFile(runtimeDirectory.resolve("app-icon.png"))::uri,
        DbusNotificationServer::connect,
        ShownNotificationsRecord(runtimeDirectory.resolve("notifications.json")),
        listener,
    )

    override fun tray(): DesktopTray = DesktopTray(::StatusNotifierItem)

    override fun loginStart(): DesktopLoginStart = XdgAutostart(xdgDirectories.autostart)

    override fun diskLabels(): DiskLabels = UdevDiskLabels

    override fun sessionScale(): SessionScale = XftSessionScale()

    override fun displayBackend(
        sessionScale: SessionScale,
        touchpadPreferences: TouchpadPreferences,
    ): DisplayBackend =
        LinuxDisplayBackend(DesktopAppVariant.current.applicationId, sessionScale, touchpadPreferences)

    override fun appearance(scope: CoroutineScope): SystemAppearance = LinuxAppearance(scope)

    override fun mediaControls(
        imageLoader: ImageLoader,
        directories: DesktopDirectories,
        scope: CoroutineScope,
    ): AnimePlayerMediaControls = MprisAnimePlayerMediaControls(PlayerArtworkFiles(imageLoader, directories, scope))

    override fun secretStore(): SecretStore = SecretServiceStore()

    override val speechProviders: Set<TtsProviderContribution>
        get() = setOf(SpeechDispatcherContribution.provider)

    override fun speechEngines(): Set<TtsEngineContribution> = setOf(SpeechDispatcherContribution.engine())

    override val chromiumSwitches = listOf(
        // The app's windows go through X11, which Chromium otherwise leaves for native Wayland whenever the session
        // is Wayland.
        "--ozone-platform=x11",
        // Chromium would otherwise encrypt its cookies and passwords with a key kept in the desktop's keyring, which
        // can ask the user to unlock it; the app's own cookie store is the one that counts and keeps no such key.
        "--password-store=basic",
    )

    override val mpv: MpvSystem = LinuxMpvSystem
}
