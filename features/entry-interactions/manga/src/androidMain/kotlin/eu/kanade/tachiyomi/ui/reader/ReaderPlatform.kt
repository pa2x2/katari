package eu.kanade.tachiyomi.ui.reader

import android.content.ClipData
import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationManagerCompat
import app.katari.core.metro.metroGraph
import app.katari.entry.interactions.reader.settings.ReaderBasePreferences
import app.katari.entry.interactions.runtime.EntryInteractionActivityGraph
import app.katari.entry.interactions.runtime.registerEntryInteractionSecureScreen
import app.katari.entry.interactions.runtime.setEntryInteractionContent
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource

fun AppCompatActivity.registerReaderSecureScreen(
    readerPreferences: ReaderBasePreferences,
    securityPreferences: SecurityPreferences,
) {
    registerEntryInteractionSecureScreen(readerPreferences, securityPreferences)
}

fun Context.openReaderPageInWebView(url: String, sourceId: Long?) {
    metroGraph<EntryInteractionActivityGraph>().entryWebViewDestination.open(this, url, title = null, sourceId)
}

fun dismissNewChaptersNotification(context: Context, entryNotificationId: Int) {
    NotificationManagerCompat.from(context).cancel(entryNotificationId)
}

/** Hosts the reader's bars and panels, which lie over the view its pages are in. */
fun ComposeView.setReaderComposeContent(
    content: @Composable () -> Unit,
) {
    setEntryInteractionContent(overContentView = true, content = content)
}

fun Context.isNightMode(): Boolean {
    return resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
}
