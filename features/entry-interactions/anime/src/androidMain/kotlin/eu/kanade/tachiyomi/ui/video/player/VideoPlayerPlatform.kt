package eu.kanade.tachiyomi.ui.video.player

import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import app.katari.entry.interactions.reader.settings.ReaderBasePreferences
import app.katari.entry.interactions.runtime.registerEntryInteractionSecureScreen
import app.katari.entry.interactions.runtime.setEntryInteractionContent
import eu.kanade.tachiyomi.core.security.SecurityPreferences

internal fun AppCompatActivity.registerAnimePlayerSecureScreen(
    readerPreferences: ReaderBasePreferences,
    securityPreferences: SecurityPreferences,
) {
    registerEntryInteractionSecureScreen(readerPreferences, securityPreferences)
}

internal inline fun ComponentActivity.setPlayerComposeContent(
    crossinline content: @Composable () -> Unit,
) {
    setEntryInteractionContent { content() }
}
