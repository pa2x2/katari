package app.katari.sync.client.part

import app.katari.sync.client.kind.profile.ProfileKind
import app.katari.sync.client.kind.profile.accountProfile
import app.katari.sync.client.preference.SyncPreferences
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.data.DatabaseHandler

/**
 * Whether this device syncs a profile, or waits for the person to say whether it comes here. One [ARRIVING] syncs too,
 * once what the account has of it is taken in.
 */
enum class ProfileSyncState(val syncs: Boolean) {
    SYNCED(syncs = true),
    ARRIVING(syncs = true),
    OFF(syncs = false),
    ASKING(syncs = false),
}

/** A profile of this device or of the account, and whether this device syncs it. */
data class ProfileSync(
    val uuid: String,
    val name: String,
    val colorSeed: Long,
    val state: ProfileSyncState,
    val isHere: Boolean,
    /** Whether the account has it too, so it can leave this device and come back. */
    val inAccount: Boolean,
) {
    /** Whether it is the profile every device starts with, which every device syncs. */
    val isDefault: Boolean get() = uuid == ProfileKind.DEFAULT_UUID
}

/** The profiles What syncs lists: this device's, then the account's that aren't here, from their records. */
@Inject
class ProfileSyncStates(private val handler: DatabaseHandler, private val preferences: SyncPreferences) {
    fun profiles(): Flow<List<ProfileSync>> = combine(
        handler.subscribeToList { sync_local_rowsQueries.profiles() },
        // A profile's first push is what puts it in the account
        handler.subscribeToList { sync_recordsQueries.byKind(ProfileKind.name) }.distinctUntilChanged(),
        preferences.profilesOff.changes(),
        preferences.profilesAsking.changes(),
        preferences.profilesArriving.changes(),
    ) { local, _, off, asking, arriving ->
        fun state(uuid: String) = when (uuid) {
            in asking -> ProfileSyncState.ASKING
            in off -> ProfileSyncState.OFF
            in arriving -> ProfileSyncState.ARRIVING
            else -> ProfileSyncState.SYNCED
        }
        handler.await {
            val here = local.map { profile ->
                ProfileSync(
                    uuid = profile.uuid,
                    name = profile.name,
                    colorSeed = profile.color_seed,
                    state = state(profile.uuid),
                    isHere = true,
                    inAccount = accountProfile(profile.uuid) != null,
                )
            }
            val away = (off + asking + arriving - local.mapTo(HashSet()) { it.uuid }).mapNotNull { uuid ->
                accountProfile(uuid)?.let {
                    ProfileSync(uuid, it.name.value, it.colorSeed.value, state(uuid), isHere = false, inAccount = true)
                }
            }
            here + away
        }
    }.distinctUntilChanged()
}
