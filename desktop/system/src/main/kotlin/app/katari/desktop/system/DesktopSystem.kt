package app.katari.desktop.system

import app.katari.core.platform.link.LinkOpener
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.power.PowerSource
import app.katari.core.platform.power.ScreenIdleInhibitor
import app.katari.desktop.application.installation.AppInstallation
import app.katari.desktop.application.instance.SingleInstance
import app.katari.desktop.autostart.DesktopLoginStart
import app.katari.desktop.display.backend.DisplayBackend
import app.katari.desktop.display.scroll.natural.TouchpadPreferences
import app.katari.desktop.display.size.SessionScale
import app.katari.desktop.notification.SystemNotifications
import app.katari.desktop.presence.ScreenLock
import app.katari.desktop.security.signin.SystemSignInCheck
import app.katari.desktop.storage.DesktopDirectories
import app.katari.desktop.storage.DiskLabels
import app.katari.desktop.tray.DesktopTray
import app.katari.entry.interactions.player.AnimePlayerMediaControls
import app.katari.presentation.kit.feedback.AppMessages
import app.katari.presentation.kit.files.SystemFileChooser
import app.katari.translation.provider.server.SecretStore
import app.katari.tts.spi.contribution.TtsEngineContribution
import app.katari.tts.spi.contribution.TtsProviderContribution
import app.katari.ui.automaticcheck.SleepCountingClock
import app.katari.video.engine.mpv.system.MpvSystem
import coil3.ImageLoader
import eu.kanade.tachiyomi.network.tls.SystemCertificateAuthorities
import kotlinx.coroutines.CoroutineScope
import java.nio.file.Path
import java.util.ServiceLoader

/**
 * The operating system the desktop app runs on: everything the app asks of it, in one place. Each system implements it
 * in a module of its own, named in that module's `META-INF/services`, and the build puts the module of the system it
 * builds for on the app's class path, where [desktopSystem] finds it. What the app asks is the same everywhere, so a
 * new system is such a module and a way to package the app for it.
 *
 * Each function makes a new object, which the app keeps for as long as it needs it; [scope][CoroutineScope]s live as
 * long as the app. Nothing starts a service of the system's before it is asked for.
 */
interface DesktopSystem {
    /** The system's name as user agents spell it, which synced devices show too, such as `Linux`. */
    val name: String

    /**
     * Readies the process for the native libraries the app loads, before any loads and before other threads start:
     * they read and write numbers through the C library, which has to format them with a decimal point.
     */
    fun prepareProcess()

    /** This build's own folders, kept apart from another build's. */
    val directories: DesktopDirectories

    fun installation(): AppInstallation

    /** The website's page with the newest stable version's packages for this system. */
    val downloadPage: String

    /** Keeps its files in [directories]' runtime directory. */
    fun singleInstance(directories: DesktopDirectories): SingleInstance

    fun signInCheck(): SystemSignInCheck

    /** The id the system was given when it was installed; null on one that has none. */
    fun machineId(): String?

    fun sleepCountingClock(): SleepCountingClock

    /**
     * [command] for a process that works for this run behind everything else: at the lowest priority, and where the
     * system can, ended with the app however the app ends. May start a process to find that out.
     */
    fun backgroundCommand(command: List<String>): List<String>

    /** What tells most display and desktop integration problems apart, sent with the app's telemetry by these names. */
    fun telemetryProperties(): Map<String, String>

    fun certificateAuthorities(): SystemCertificateAuthorities

    fun networkConnectivity(scope: CoroutineScope): NetworkConnectivity

    fun powerSource(scope: CoroutineScope): PowerSource

    fun screenIdleInhibitor(): ScreenIdleInhibitor

    fun screenLock(scope: CoroutineScope): ScreenLock

    /** Tells of a link nothing opened through [messages]. */
    fun linkOpener(messages: AppMessages): LinkOpener

    /** [fallback] is the window toolkit's own, for a desktop that has none to offer. */
    fun fileChooser(fallback: SystemFileChooser): SystemFileChooser

    /** Keeps what a later run needs to know of the notifications in [runtimeDirectory]. */
    fun notifications(runtimeDirectory: Path, listener: SystemNotifications.Listener): SystemNotifications

    fun tray(): DesktopTray

    fun loginStart(): DesktopLoginStart

    fun diskLabels(): DiskLabels

    fun sessionScale(): SessionScale

    fun displayBackend(sessionScale: SessionScale, touchpadPreferences: TouchpadPreferences): DisplayBackend

    fun appearance(scope: CoroutineScope): SystemAppearance

    /** Loads artwork through [imageLoader] and keeps it where the system reads it, in [directories]. */
    fun mediaControls(
        imageLoader: ImageLoader,
        directories: DesktopDirectories,
        scope: CoroutineScope,
    ): AnimePlayerMediaControls

    fun secretStore(): SecretStore

    val speechProviders: Set<TtsProviderContribution>

    fun speechEngines(): Set<TtsEngineContribution>

    /** Chromium's command line switches that only this system needs, each as `--name=value`. */
    val chromiumSwitches: List<String>

    val mpv: MpvSystem
}

/** The [DesktopSystem] on the class path; asked for once, as the app starts. */
fun desktopSystem(): DesktopSystem = ServiceLoader.load(DesktopSystem::class.java).singleOrNull()
    ?: error("This build of Katari runs on no desktop system, or on more than one")
