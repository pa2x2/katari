package eu.kanade.tachiyomi.ui.base.delegate

import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import app.katari.android.di.appGraph
import eu.kanade.tachiyomi.core.security.setSecureScreen
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/** Keeps the activity out of screenshots and recent apps while the "Secure screen" setting asks for it. */
fun AppCompatActivity.registerSecureScreen() {
    appGraph.securityPreferences.screenKeptSecure(appGraph.basePreferences.incognitoMode)
        .onEach(window::setSecureScreen)
        .launchIn(lifecycleScope)
}
