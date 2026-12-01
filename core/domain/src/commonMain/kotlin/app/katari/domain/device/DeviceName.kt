package app.katari.domain.device

import app.katari.core.common.platform.ThisDevice
import app.katari.profiles.core.ProfileStore
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import tachiyomi.core.common.preference.Preference

/**
 * What Katari calls this device wherever it lists it among the person's devices, such as a sync account's device list
 * and the folder Google Drive keeps its backups in: the name the person gave it, else what the platform calls it.
 * Reading it may take a lookup, such as the computer's host name.
 */
@Inject
class DeviceName(profileStore: ProfileStore, private val device: ThisDevice) {
    // App state, so no backup carries it to another device. The key is sync's, which named the device first
    private val given: Preference<String> =
        profileStore.basePreferenceStore().getString(Preference.appStateKey("sync_device_name"))

    fun get(): String = given.get().ifBlank { device.platformName() }

    fun changes(): Flow<String> = given.changes().map { it.ifBlank { device.platformName() } }.flowOn(Dispatchers.IO)

    /** What the platform calls the device, which a blank name goes back to. */
    fun platformName(): String = device.platformName()

    /** Names the device [name]; a blank one gives it the platform's name again. */
    fun rename(name: String) {
        given.set(name.trim())
    }
}
