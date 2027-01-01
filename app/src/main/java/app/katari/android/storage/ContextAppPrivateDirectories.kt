package app.katari.android.storage

import android.content.Context
import app.katari.core.platform.storage.AppPrivateDirectories
import dev.zacsweers.metro.Inject
import okio.Path
import okio.Path.Companion.toOkioPath

@Inject
class ContextAppPrivateDirectories(private val context: Context) : AppPrivateDirectories {
    override val cache: Path
        get() = context.cacheDir.toOkioPath()

    override val files: Path
        get() = context.filesDir.toOkioPath()

    override val noBackupFiles: Path
        get() = context.noBackupFilesDir.toOkioPath()
}
