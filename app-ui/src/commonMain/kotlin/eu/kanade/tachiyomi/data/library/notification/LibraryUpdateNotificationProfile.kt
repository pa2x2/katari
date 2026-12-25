package eu.kanade.tachiyomi.data.library.notification

import app.katari.profiles.core.ProfileDatabase
import app.katari.profiles.core.ProfileManager
import dev.zacsweers.metro.Inject

/** What the notifications of one profile's update show, which needn't be the active profile. */
data class LibraryUpdateNotificationProfile(
    val id: Long,
    /** [ProfileManager.notificationLabel] */
    val label: String?,
    /** [ProfileManager.hidesNotificationContent] */
    val hidesContent: Boolean,
)

@Inject
class LibraryUpdateNotificationProfiles(
    private val profileDatabase: ProfileDatabase,
    private val profileManager: ProfileManager,
) {
    suspend fun resolve(profileId: Long): LibraryUpdateNotificationProfile {
        return LibraryUpdateNotificationProfile(
            id = profileId,
            label = profileManager.notificationLabel(profileId),
            hidesContent = profileManager.hidesNotificationContent(profileId),
        )
    }

    suspend fun name(profileId: Long): String? = profileDatabase.getProfileById(profileId)?.name
}
