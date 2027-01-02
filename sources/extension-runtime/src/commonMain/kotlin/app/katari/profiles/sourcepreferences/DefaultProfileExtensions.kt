package app.katari.profiles.sourcepreferences

import app.katari.profiles.core.ProfileExtensions
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.extension.ExtensionManager

/** The loaded extensions, whose settings each profile has its own of. */
@Inject
@ContributesBinding(AppScope::class)
class DefaultProfileExtensions(
    private val extensionManager: ExtensionManager,
    private val sourceSettings: SourceSettings,
) : ProfileExtensions {
    override suspend fun installedSourceIds(): Set<Long> = extensionManager.getLoadedExtensions()
        .flatMap { extension -> extension.sources.map { source -> source.id } }
        .toSet()

    override fun deleteSettings(profileId: Long) = sourceSettings.deleteProfile(profileId)
}
