package app.katari.presentation.kit.focus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.util.system.DeviceUtil

@Composable
actual fun workedByRemote(): Boolean {
    val context = LocalContext.current
    return remember(context) { DeviceUtil.isTv(context) }
}
