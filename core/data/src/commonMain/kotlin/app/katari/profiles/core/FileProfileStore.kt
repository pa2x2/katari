package app.katari.profiles.core

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import logcat.LogPriority
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM
import tachiyomi.core.common.preference.FilePreferenceStore
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceFilesDirectory
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.ActiveProfileProvider
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

/**
 * The preference stores Android keeps in one file with profile-prefixed keys, as one file each in the platform's
 * [PreferenceFilesDirectory]: `base.json` for what all profiles share, and `profiles/<id>/profile.json`, `app-state.json` and
 * `private.json` for each profile. Every file has a single store that all callers share, since two stores on one file
 * would each overwrite the other's writes.
 *
 * The active profile is remembered in the base store under the key Android uses. The stores asked for without a
 * profile ID follow it, as Android's do, so preference classes created once read and write whichever profile is active.
 */
@Inject
@SingleIn(AppScope::class)
class FileProfileStore(private val directory: PreferenceFilesDirectory) : ProfileStore, ActiveProfileProvider {

    private val stores = ConcurrentHashMap<Path, FilePreferenceStore>()
    private val writeObservers = CopyOnWriteArraySet<(PreferenceWrite) -> Unit>()
    private val profilesPreferences = ProfilesPreferences(basePreferenceStore())
    private val activeProfile = MutableStateFlow(profilesPreferences.activeProfileId.get())

    private val activeProfileStore = ActiveProfilePreferenceStore(activeProfile, ::profileStore)
    private val activeAppStateStore = ActiveProfilePreferenceStore(activeProfile, ::appStateStore)
    private val activePrivateStore = ActiveProfilePreferenceStore(activeProfile, ::privateStore)

    override val currentProfileId: Long
        get() = activeProfile.value

    override val currentProfileIdFlow: Flow<Long> = activeProfile.asStateFlow()

    override val activeProfileId: Long
        get() = currentProfileId

    override val activeProfileIdFlow: Flow<Long>
        get() = currentProfileIdFlow

    override fun setCurrentProfileId(profileId: Long) {
        profilesPreferences.activeProfileId.set(profileId)
        activeProfile.value = profileId
    }

    override fun basePreferenceStore(): PreferenceStore = store(baseFile())

    override fun profileStore(): PreferenceStore = activeProfileStore

    override fun profileStore(profileId: Long): PreferenceStore = store(profileFile(profileId, PROFILE_FILE))

    override fun appStateStore(): PreferenceStore = activeAppStateStore

    override fun appStateStore(profileId: Long): PreferenceStore = store(profileFile(profileId, APP_STATE_FILE))

    override fun privateStore(): PreferenceStore = activePrivateStore

    override fun privateStore(profileId: Long): PreferenceStore = store(profileFile(profileId, PRIVATE_FILE))

    override fun isProfilePreference(preference: Preference<*>): Boolean =
        listOf(activeProfileStore, activeAppStateStore, activePrivateStore).any { it.owns(preference) } ||
            stores.any { (path, store) -> path != baseFile() && store.owns(preference) }

    // Each profile keeps its preferences in files of its own, under the keys they are asked for.
    override fun preferenceKey(preference: Preference<*>): String = preference.key()

    // Only the shared store and each profile's own: what the app-state and private files hold never leaves the device.
    override fun watchPreferenceWrites(listener: (PreferenceWrite) -> Unit): AutoCloseable {
        writeObservers += listener
        return AutoCloseable { writeObservers -= listener }
    }

    // The stores stay open, empty, for a new profile that gets the same ID.
    override fun deleteProfileState(profileId: Long) {
        PROFILE_FILES.forEach { name -> store(profileFile(profileId, name)).clear() }
        val directory = profileDirectory(profileId)
        // Something besides the preferences may live there; it belongs to whoever put it there.
        if (FileSystem.SYSTEM.listOrNull(directory)?.isEmpty() != true) return
        try {
            FileSystem.SYSTEM.delete(directory)
        } catch (e: IOException) {
            logcat(LogPriority.ERROR, e) { "Could not delete $directory" }
        }
    }

    private fun baseFile(): Path = directory.path / "base.json"

    private fun profilesDirectory(): Path = directory.path / "profiles"

    private fun profileDirectory(profileId: Long): Path = profilesDirectory() / profileId.toString()

    private fun profileFile(profileId: Long, name: String): Path = profileDirectory(profileId) / name

    // Every store tells the observers of its writes from its creation, so a store opened while they listen is heard.
    private fun store(path: Path): FilePreferenceStore = stores.computeIfAbsent(path) {
        FilePreferenceStore(path.toNioPath()).apply {
            val profileId = profileIdOf(path)
            if (path == baseFile() || profileId != null) {
                addWriteListener { key ->
                    if (writeObservers.isNotEmpty()) {
                        val write = PreferenceWrite(profileId, key)
                        writeObservers.forEach { it(write) }
                    }
                }
            }
        }
    }

    /** The profile whose own preferences [path] holds, or null for any other file. */
    private fun profileIdOf(path: Path): Long? {
        if (path.name != PROFILE_FILE || path.parent?.parent != profilesDirectory()) return null
        return path.parent?.name?.toLongOrNull()
    }

    private companion object {
        const val PROFILE_FILE = "profile.json"
        const val APP_STATE_FILE = "app-state.json"
        const val PRIVATE_FILE = "private.json"
        val PROFILE_FILES = listOf(PROFILE_FILE, APP_STATE_FILE, PRIVATE_FILE)
    }
}
