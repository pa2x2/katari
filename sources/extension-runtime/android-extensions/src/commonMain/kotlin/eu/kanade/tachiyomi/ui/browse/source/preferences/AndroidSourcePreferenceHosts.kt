package eu.kanade.tachiyomi.ui.browse.source.preferences

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.source.EntrySourceSettingsFeature
import app.katari.entry.interactions.source.EntrySourceSettingsResolution
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.extension.platform.ExtensionContexts

@Inject
@ContributesBinding(AppScope::class)
class AndroidSourcePreferenceHosts(
    private val settingsFeature: EntrySourceSettingsFeature,
    private val contexts: ExtensionContexts,
) : SourcePreferenceHosts {
    override fun open(sourceId: Long, context: PlatformContext): SourcePreferenceHost? =
        when (val settings = settingsFeature.resolve(sourceId)) {
            is EntrySourceSettingsResolution.Available ->
                AndroidSourcePreferenceHost(contexts.shownIn(context), settings)
            else -> null
        }
}
