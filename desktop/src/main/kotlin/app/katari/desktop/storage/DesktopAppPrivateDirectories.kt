package app.katari.desktop.storage

import app.katari.core.platform.storage.AppPrivateDirectories
import dev.zacsweers.metro.Inject
import okio.Path
import okio.Path.Companion.toOkioPath

/** Files the app keeps until it deletes them go to the data directory, beside the database. */
@Inject
class DesktopAppPrivateDirectories(private val directories: DesktopDirectories) : AppPrivateDirectories {
    override val cache: Path
        get() = directories.cache.toOkioPath()

    override val files: Path
        get() = directories.data.toOkioPath()

    // Nothing backs up the whole computer on the app's behalf, so these sit beside the other files it keeps.
    override val noBackupFiles: Path
        get() = directories.data.toOkioPath()
}
