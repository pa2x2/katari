package app.katari.core.common.platform

/**
 * What the platform says about this device, for the places that list it among the person's other devices, such as a
 * sync account's device list. Those name it by the name the person gave it, falling back to [platformName].
 */
@PlatformFacility
interface ThisDevice {
    /** What the platform calls the device, such as the phone's name in its settings or the computer's host name. */
    fun platformName(): String

    /** Free text naming the platform, such as "Android". */
    val platform: String

    /** The app's version as About names it; cheap to read, where the device's name may not be. */
    val appVersion: String

    /**
     * What tells this machine from another one the app's data was copied to; null where the platform doesn't say, or
     * lets no app data be copied. It never leaves the device.
     */
    val machineId: String?
}
