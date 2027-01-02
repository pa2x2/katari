package eu.kanade.tachiyomi.data.cache

import android.content.Context
import dev.zacsweers.metro.Inject
import okio.Path
import okio.Path.Companion.toOkioPath
import java.io.File

/** Both kinds of cover in the app's external files, or in its internal files where there is no external storage. */
@Inject
class AndroidCoverCacheDirectories(private val context: Context) : CoverCacheDirectories {
    override val covers: Path
        get() = filesDir(COVERS_DIR)

    override val customCovers: Path
        get() = filesDir(CUSTOM_COVERS_DIR)

    private fun filesDir(dir: String): Path {
        val directory = context.getExternalFilesDir(dir) ?: File(context.filesDir, dir).also { it.mkdirs() }
        return directory.toOkioPath()
    }

    private companion object {
        const val COVERS_DIR = "covers"
        const val CUSTOM_COVERS_DIR = "covers/custom"
    }
}
