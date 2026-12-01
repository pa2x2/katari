package app.katari.backup.googledrive.account

/**
 * The private properties Katari sets on what it makes in Drive, which only Katari sees: they find its folders and
 * backups wherever the person moves or renames them, and carry what Restore lists about each backup.
 */
internal object DriveProperties {
    /** What a file is to Katari: [KIND_FOLDER] for the Katari folder, [KIND_BACKUP] for a backup. */
    const val KIND = "katari"
    const val KIND_FOLDER = "backups"
    const val KIND_BACKUP = "backup"

    /** The installation that made a device folder or a backup, and its name then. */
    const val DEVICE = "katariDevice"
    const val DEVICE_NAME = "katariDeviceName"

    /** A backup's creation time in epoch milliseconds, how many profiles it holds, and whether the person made it. */
    const val MADE_AT = "katariMadeAt"
    const val PROFILES = "katariProfiles"
    const val MANUAL = "katariManual"

    fun has(key: String, value: String) = "appProperties has { key='$key' and value='$value' }"
}
