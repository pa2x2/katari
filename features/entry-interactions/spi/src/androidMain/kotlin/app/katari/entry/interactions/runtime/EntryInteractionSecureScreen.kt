package app.katari.entry.interactions.runtime

import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import app.katari.entry.interactions.reader.settings.ReaderBasePreferences
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.core.security.setSecureScreen
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/** Applies the app's secure-screen policy to a reader or player owned by an entry interaction. */
fun AppCompatActivity.registerEntryInteractionSecureScreen(
    readerPreferences: ReaderBasePreferences,
    securityPreferences: SecurityPreferences,
) {
    securityPreferences.screenKeptSecure(readerPreferences.incognitoMode)
        .onEach(window::setSecureScreen)
        .launchIn(lifecycleScope)
}
