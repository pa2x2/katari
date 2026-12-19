package eu.kanade.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.source.sourceSignIn
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow

/**
 * How a screen words the errors of a source's calls and what it offers to fix them: a source that needs the person signed
 * in says "Sign in to <source>", and [signIn] gives the action opening its sign-in page.
 */
@Stable
class SourceErrorPresentation internal constructor(
    val message: (Throwable) -> String,
    /** Opens the sign-in page [error] asks for; null when it asks for none, or there is no web view to sign in on. */
    val signIn: (error: Throwable) -> (() -> Unit)?,
)

/**
 * [SourceErrorPresentation] for errors of [sourceId]'s calls. Once the person comes back from signing in, [onSignedIn]
 * loads again what failed.
 */
@Composable
fun rememberSourceErrorPresentation(sourceId: Long?, onSignedIn: () -> Unit): SourceErrorPresentation {
    val context = currentPlatformContext()
    val graph = LocalAppUiGraph.current
    val navigator = LocalNavigator.currentOrThrow
    val errorMessages = graph.sourceErrorMessages
    val webView = graph.webViewDestination
    var signingIn by rememberSaveable { mutableStateOf(false) }
    val currentOnSignedIn by rememberUpdatedState(onSignedIn)
    // The sign-in page covers this screen, which leaves composition until the person comes back to it
    LaunchedEffect(Unit) {
        if (signingIn) {
            signingIn = false
            currentOnSignedIn()
        }
    }
    return remember(context, errorMessages, webView, navigator, sourceId) {
        SourceErrorPresentation(
            message = { error -> errorMessages.message(context, error, sourceId) },
            signIn = signIn@{ error ->
                val request = error.sourceSignIn() ?: return@signIn null
                if (sourceId == null || !webView.isAvailable) return@signIn null
                {
                    signingIn = true
                    val sourceName = graph.sourceManager.getDisplayInfo(sourceId).name
                    navigator.push(webView.screen(request.url, sourceName, sourceId, headers = emptyMap()))
                }
            },
        )
    }
}
