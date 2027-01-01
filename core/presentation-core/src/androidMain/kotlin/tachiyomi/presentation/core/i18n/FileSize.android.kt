package tachiyomi.presentation.core.i18n

import android.content.Context
import android.content.res.Configuration
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import tachiyomi.i18n.locale.formatLocale

@Composable
actual fun fileSize(bytes: Long): String {
    val context = rememberFormatContext()
    return remember(context, bytes) { Formatter.formatFileSize(context, bytes) }
}

@Composable
actual fun shortFileSize(bytes: Long): String {
    val context = rememberFormatContext()
    return remember(context, bytes) { Formatter.formatShortFileSize(context, bytes) }
}

/** Android's formatter takes its locale, and with it its digits, from a context. */
@Composable
private fun rememberFormatContext(): Context {
    val context = LocalContext.current
    return remember(context) {
        context.createConfigurationContext(Configuration().apply { setLocale(formatLocale()) })
    }
}
