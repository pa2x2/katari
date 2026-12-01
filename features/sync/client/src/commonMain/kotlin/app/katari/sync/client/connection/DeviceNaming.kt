package app.katari.sync.client.connection

import app.katari.core.common.platform.ThisDevice
import app.katari.sync.client.message.MessageHandlers
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.protocol.device.DeviceDescription
import dev.zacsweers.metro.Inject

/**
 * How this device presents itself in its account's device list: the name the person gave it here, else the
 * platform's name for it, with its platform, the app's version and the kinds of message it acts on. The description
 * goes with every pull, so a new name, or the kinds a newer app takes, reach the account with the next sync.
 */
@Inject
class DeviceNaming(
    private val device: ThisDevice,
    private val preferences: SyncPreferences,
    private val handlers: MessageHandlers,
) {
    fun description(): DeviceDescription =
        DeviceDescription(name(), device.platform, device.appVersion, messageKinds = handlers.kinds())

    fun name(): String = preferences.deviceName.get().ifBlank { device.platformName() }

    fun platformName(): String = device.platformName()

    /** Names the device [name]; a blank one gives it the platform's name again. */
    fun rename(name: String) {
        preferences.deviceName.set(name.trim().take(DeviceDescription.MAX_FIELD_LENGTH))
    }

    /** Numbers the device's name when another device of the account, whose names are [others], already has it. */
    fun setApart(others: Collection<String>) {
        val name = name()
        val apart = nameApart(name, others)
        if (apart != name) preferences.deviceName.set(apart)
    }
}

/**
 * [name], or the first of "name 2", "name 3" and on that none of [taken] is, ignoring case, since two phones of one
 * model both call themselves by it. The number stays within the server's length limit.
 */
internal fun nameApart(name: String, taken: Collection<String>): String {
    val names = taken.mapTo(HashSet()) { it.trim().lowercase() }
    if (name.lowercase() !in names) return name
    return generateSequence(2) { it + 1 }
        .map { number -> "${name.take(DeviceDescription.MAX_FIELD_LENGTH - " $number".length).trimEnd()} $number" }
        .first { it.lowercase() !in names }
}
