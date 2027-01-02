package app.katari.desktop.webview

import app.katari.desktop.display.size.SessionScale
import app.katari.desktop.storage.DesktopDirectories
import app.katari.desktop.system.DesktopSystem
import app.katari.webview.jcef.runtime.JcefHost
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.network.NetworkPreferences
import java.awt.GraphicsEnvironment
import java.nio.file.Files
import java.nio.file.Path

/**
 * Chromium's view of the desktop and the app: the session's scale, the app's cache folder and user agent, and the
 * system's own switches.
 */
@Inject
class DesktopJcefHost(
    private val system: DesktopSystem,
    private val sessionScale: SessionScale,
    private val directories: DesktopDirectories,
    private val networkPreferences: NetworkPreferences,
) : JcefHost {
    // Where the session leaves no scale to the app, the windows' own scale is the session's
    override val deviceScaleFactor: Double
        get() = sessionScale.pixelsPerDp?.toDouble()
            ?: GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
                .defaultTransform.scaleX

    override val userAgent: String
        get() = networkPreferences.defaultUserAgent.get().trim()

    override val dataDirectory: Path
        get() = Files.createDirectories(directories.cache.resolve(DATA_DIRECTORY_NAME))

    override val systemSwitches: List<String>
        get() = system.chromiumSwitches

    private companion object {
        const val DATA_DIRECTORY_NAME = "web-view"
    }
}
