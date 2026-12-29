package app.katari.android.storage

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Environment
import androidx.core.net.toUri
import logcat.LogPriority
import tachiyomi.core.common.storage.OwnFolder
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.io.IOException

/**
 * A folder named [name] in the device's Documents, where an app may keep files without asking and they outlive it.
 *
 * Android ties the files there to the install that made them: once Katari is installed again, or its data is cleared,
 * it can neither read nor replace the old ones, which stay in the way of new ones with their names. So an install marks
 * its folder with a file, and one that finds a marker it can't read takes the next numbered name.
 */
class DocumentsOwnFolder(private val name: String) : OwnFolder {
    override fun make(): String? {
        val documents = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        return (1..MAX_FOLDERS).asSequence()
            .map { File(documents, if (it == 1) name else "$name $it") }
            .firstOrNull(::claim)
            ?.toUri()
            ?.toString()
    }

    private fun claim(folder: File): Boolean {
        val marker = File(folder, MARKER)
        return try {
            folder.mkdirs()
            marker.createNewFile() || marker.inputStream().use { true }
        } catch (e: IOException) {
            logcat(LogPriority.INFO, e) { "$folder belongs to another install" }
            false
        }
    }

    private companion object {
        const val MARKER = ".katari"
        const val MAX_FOLDERS = 100
    }
}

/**
 * Whether this is a TV without a folder picker. Most TVs answer for the picker with a stub that only says no app can
 * do this, so asking whether anything opens isn't enough.
 */
internal fun Context.isTvWithoutFolderPicker(): Boolean {
    if (!packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)) return false
    val picker = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).resolveActivity(packageManager)
    return picker == null || picker.packageName == TV_STUBS_PACKAGE
}

private const val TV_STUBS_PACKAGE = "com.android.tv.frameworkpackagestubs"
