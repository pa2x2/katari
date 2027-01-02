package app.katari.android.picture

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import androidx.core.content.getSystemService
import app.katari.core.platform.picture.ExportedPicture
import app.katari.core.platform.picture.PictureExport
import dev.zacsweers.metro.Inject
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext

@Inject
class AndroidPictureExport(
    private val application: Application,
    private val files: PictureFiles,
) : PictureExport {
    override val offersSaving: Boolean = true

    override suspend fun save(picture: ExportedPicture, folder: String?, notifies: Boolean) {
        val notifier = SavedPictureNotifier(application).takeIf { notifies }
        notifier?.onClear()
        try {
            val uri = withIOContext { files.savePicture(picture, folder) }
            withUIContext { notifier?.onComplete(uri) }
        } catch (e: Throwable) {
            notifier?.onError(e.message)
            throw e
        }
    }

    override suspend fun copy(picture: ExportedPicture) {
        val uri = withIOContext { files.cachePicture(picture) }
        val clipboard = application.getSystemService<ClipboardManager>() ?: return
        withUIContext { clipboard.setPrimaryClip(ClipData.newUri(application.contentResolver, "", uri)) }
    }
}
