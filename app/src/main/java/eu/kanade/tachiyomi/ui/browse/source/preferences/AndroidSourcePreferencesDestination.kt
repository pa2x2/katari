package eu.kanade.tachiyomi.ui.browse.source.preferences

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.source.EntrySourceSettingsFeature
import app.katari.entry.interactions.source.EntrySourceSettingsResolution
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.ui.setting.SettingsActivity

/** Opens a source's settings in the settings activity over a reader or player. */
@Inject
class AndroidSourcePreferencesDestination(
    private val settingsFeature: EntrySourceSettingsFeature,
) : SourcePreferencesDestination {
    override fun isAvailable(sourceId: Long): Boolean =
        settingsFeature.resolve(sourceId) is EntrySourceSettingsResolution.Available

    override fun open(context: PlatformContext, sourceId: Long) =
        context.startActivity(SettingsActivity.sourceSettingsIntent(context, sourceId))
}
