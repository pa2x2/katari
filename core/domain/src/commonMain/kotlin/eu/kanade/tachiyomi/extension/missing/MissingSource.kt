package eu.kanade.tachiyomi.extension.missing

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.extension.ExtensionManagement
import eu.kanade.tachiyomi.extension.kind.ExtensionCompatibility
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.takeWhile
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.source.identity.SourceIdentityRepository

/**
 * Why the source [sourceId] is missing and what brings it back: trusting its installed extension or installing one a
 * store lists.
 */
class MissingSource internal constructor(
    private val sourceId: Long,
    private val extensions: ExtensionManagement,
    private val compatibility: ExtensionCompatibility,
    private val sourceIdentities: SourceIdentityRepository,
) {
    val cause: Flow<MissingSourceCause> = combine(
        extensions.listingsBySource,
        extensions.notLoaded,
    ) { listings, notLoaded ->
        // One that isn't loaded doesn't say which sources it has
        val pkgName = if (notLoaded.isEmpty()) {
            null
        } else {
            listings[sourceId]?.pkgName ?: sourceIdentities.find(sourceId)?.provider?.packageName
        }
        notLoaded.find { it.pkgName == pkgName }?.let(MissingSourceCause::NotLoaded) ?: MissingSourceCause.NotInstalled
    }

    /**
     * `null` when extensions can't be installed here, no added store lists it, none that this app can install from, or
     * installing it wouldn't help.
     */
    val listing: Flow<Extension.Available?> = channelFlow {
        // Only the library's missing sources read the stores' lists otherwise, and a feed's source may be in none
        launchIO { extensions.fetchListingsOnce() }
        combine(extensions.listingsBySource, cause) { listings, cause ->
            listings[sourceId]?.takeIf {
                extensions.isInstallOffered && cause.isFixedByInstalling && compatibility.cantInstall(it) == null
            }
        }.collect { send(it) }
    }

    private val ownStep = MutableStateFlow<InstallStep>(InstallStep.Idle)

    /**
     * The step of the listed extension's install wherever in the app it started, as for another source of the same
     * extension; once none is under way, how the last one [install] ran ended.
     */
    val installStep: Flow<InstallStep> = combine(listing, extensions.installSteps, ownStep) { listing, steps, own ->
        listing?.let { steps[it.pkgName] } ?: own
    }

    fun trust(extension: Extension.NotLoaded) = extensions.trust(extension)

    /** Returns how it ended. */
    suspend fun install(listing: Extension.Available): InstallStep {
        extensions.install(listing)
            .takeWhile {
                ownStep.value = it
                !it.isCompleted()
            }
            .collect {}
        return ownStep.value
    }
}

@Inject
class MissingSources(
    private val extensions: ExtensionManagement,
    private val compatibility: ExtensionCompatibility,
    private val sourceIdentities: SourceIdentityRepository,
) {
    fun of(sourceId: Long): MissingSource = MissingSource(sourceId, extensions, compatibility, sourceIdentities)
}
