package app.katari.desktop.source

import app.katari.core.platform.PlatformContext
import app.katari.desktop.window.WindowPlatformContext
import app.katari.entry.interactions.source.EntrySourceSettingsFeature
import app.katari.entry.interactions.source.EntrySourceSettingsResolution
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourcePreferencesDestination

/** Opens a source's settings on the navigator of the window the call comes from, over the screen it shows. */
@Inject
class WindowSourcePreferencesDestination(
    private val settingsFeature: EntrySourceSettingsFeature,
) : SourcePreferencesDestination {
    override fun isAvailable(sourceId: Long): Boolean =
        settingsFeature.resolve(sourceId) is EntrySourceSettingsResolution.Available

    override fun open(context: PlatformContext, sourceId: Long) {
        val navigator = (context as? WindowPlatformContext)?.navigator
            ?: error("A source's settings open only from a window that shows the app's screens")
        navigator.push(screen(sourceId))
    }
}
