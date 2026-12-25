package app.katari.profiles.core

import app.katari.entry.interactions.download.host.EntryOtherProfile
import app.katari.entry.interactions.download.host.EntryOtherProfiles
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

@Inject
@ContributesBinding(AppScope::class)
class OtherProfiles(private val profileManager: () -> ProfileManager) : EntryOtherProfiles {
    override suspend fun get(): List<EntryOtherProfile> {
        val manager = profileManager()
        return manager.profiles.value
            .filter { it.id != manager.activeProfileId }
            .map { EntryOtherProfile(id = it.id, name = it.name, isLocked = manager.isLockedAway(it.id)) }
    }
}
