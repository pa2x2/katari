package app.katari.core.common.platform

/**
 * What the platform says about this device, for the places that list it among the person's other devices: a sync
 * account's device list, which puts the name the person gave the device in place of [platformName], and the folders
 * cloud storage keeps each device's backups in.
 */
@PlatformFacility
interface ThisDevice {
    /** What the platform calls the device, such as the phone's name in its settings or the computer's host name. */
    fun platformName(): String

    /** Free text naming the platform, such as "Android". */
    val platform: String

    /** The app's version as About names it; cheap to read, where the device's name may not be. */
    val appVersion: String
}
