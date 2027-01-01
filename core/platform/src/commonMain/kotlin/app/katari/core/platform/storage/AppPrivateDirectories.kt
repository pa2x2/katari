package app.katari.core.platform.storage

import app.katari.core.common.platform.PlatformFacility
import okio.Path

/** The directories only the app itself sees, as the platform it runs on keeps them. Both exist when read. */
@PlatformFacility
interface AppPrivateDirectories {
    /** Files the app can do without, which the system or the user may clear at any time. */
    val cache: Path

    /** Files the app keeps until it deletes them itself. */
    val files: Path

    /** Files the app keeps until it deletes them itself, which a backup of the whole device leaves out. */
    val noBackupFiles: Path
}
