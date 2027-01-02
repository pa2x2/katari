package app.katari.android.share

import android.content.Intent
import androidx.core.net.toUri
import app.katari.android.picture.PictureFiles
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.picture.ExportedPicture
import app.katari.core.platform.share.ShareSheet
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource

/** The system share sheet. It toasts why when it can't open for a link or a text. */
@Inject
class AndroidShareSheet(private val files: PictureFiles) : ShareSheet {
    override fun shareLink(context: PlatformContext, url: String) =
        open(context, url.toUri().toShareIntent(context, type = "text/plain"))

    override fun shareText(context: PlatformContext, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        open(context, Intent.createChooser(intent, context.stringResource(MR.strings.action_share)))
    }

    private fun open(context: PlatformContext, sheet: Intent) {
        try {
            context.startActivity(sheet)
        } catch (e: Exception) {
            context.toast(e.message)
        }
    }

    override suspend fun sharePicture(context: PlatformContext, picture: ExportedPicture, message: String?) {
        val uri = withIOContext { files.cachePicture(picture) }
        withUIContext { context.startActivity(uri.toShareIntent(context, message = message)) }
    }
}
