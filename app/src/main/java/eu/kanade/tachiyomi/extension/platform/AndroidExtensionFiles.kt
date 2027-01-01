package eu.kanade.tachiyomi.extension.platform

import android.content.Context
import dev.zacsweers.metro.Inject
import okio.Path
import okio.Path.Companion.toOkioPath
import java.io.File

@Inject
class AndroidExtensionFiles(private val context: Context) : ExtensionFiles {
    override val fileExtensionRoot: Path
        get() = File(context.filesDir, "extensions").toOkioPath()

    override val privateApkDir: Path
        get() = File(context.filesDir, "exts").toOkioPath()

    override val downloadDir: Path
        get() = context.cacheDir.toOkioPath()
}
