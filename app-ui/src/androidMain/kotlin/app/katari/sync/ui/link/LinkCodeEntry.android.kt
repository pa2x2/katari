package app.katari.sync.ui.link

import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.QrCodeScanner
import app.katari.presentation.kit.focus.workedByRemote
import tachiyomi.i18n.*

@Composable
internal actual fun rememberLinkCodeEntry(): LinkCodeEntry {
    val context = LocalContext.current
    // A TV's camera sits on top of it, and can't be pointed at a code
    val byRemote = workedByRemote()
    return remember(context, byRemote) {
        val hasCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        if (hasCamera && !byRemote) ScannedLinkCode else TypedLinkCode
    }
}

private val ScannedLinkCode = LinkCodeEntry(
    label = MR.strings.sync_scan_code,
    icon = MaterialSymbols.Rounded.QrCodeScanner,
    screen = { ScanCodeScreen(typedAddress = it) },
)
