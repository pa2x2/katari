package app.katari.android.storage

import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.core.net.toUri
import app.katari.core.common.device.isTvWithoutAppFor
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.storage.FolderProvider
import tachiyomi.core.common.storage.OwnFolder
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource
import java.io.File

@Inject
@SingleIn(AppScope::class)
class AndroidStorageFolderProvider(
    private val context: Context,
) : FolderProvider {

    override val ownFolder: OwnFolder? by lazy {
        if (context.isTvWithoutAppFor(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE))) {
            DocumentsOwnFolder(context.stringResource(MR.strings.app_name))
        } else {
            null
        }
    }

    override fun directory(): File {
        return File(
            Environment.getExternalStorageDirectory().absolutePath + File.separator +
                context.stringResource(MR.strings.app_name),
        )
    }

    override fun path(): String {
        return directory().toUri().toString()
    }
}
