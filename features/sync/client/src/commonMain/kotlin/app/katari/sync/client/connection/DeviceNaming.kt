package app.katari.sync.client.connection

import app.katari.core.common.platform.ThisDevice
import app.katari.domain.device.DeviceName
import app.katari.sync.client.message.MessageHandlers
import app.katari.sync.protocol.device.DeviceDescription
import dev.zacsweers.metro.Inject

/**
 * How this device presents itself in its account's device list: its [DeviceName], with its platform, the app's
 * version and the kinds of message it acts on. The description goes with every pull, so a new name, or the kinds a
 * newer app takes, reach the account with the next sync.
 */
@Inject
class DeviceNaming(
    private val device: ThisDevice,
    private val deviceName: DeviceName,
    private val handlers: MessageHandlers,
) {
    fun description(): DeviceDescription =
        DeviceDescription(name(), device.platform, device.appVersion, messageKinds = handlers.kinds())

    fun name(): String = deviceName.get()

    fun platformName(): String = deviceName.platformName()

    /** Names the device [name], within what the server takes; a blank one gives it the platform's name again. */
    fun rename(name: String) {
        deviceName.rename(name.trim().take(DeviceDescription.MAX_FIELD_LENGTH))
    }

    /** Numbers the device's name when another device of the account, whose names are [others], already has it. */
    fun setApart(others: Collection<String>) {
        val name = name()
        val apart = nameApart(name, others)
        if (apart != name) deviceName.rename(apart)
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
