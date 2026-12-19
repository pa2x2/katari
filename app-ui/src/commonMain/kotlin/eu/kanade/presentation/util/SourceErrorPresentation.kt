package eu.kanade.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.source.rememberSourceSignInReturn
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
    val webViewFeature = graph.entryWebViewFeature
    val startSignIn = rememberSourceSignInReturn(onSignedIn)
    return remember(context, errorMessages, webView, webViewFeature, navigator, sourceId, startSignIn) {
        SourceErrorPresentation(
            message = { error -> errorMessages.message(context, error, sourceId) },
            signIn = signIn@{ error ->
                if (sourceId == null || !webView.isAvailable) return@signIn null
                val signIn = webViewFeature.resolveSignIn(sourceId, error) ?: return@signIn null
                {
                    startSignIn()
                    navigator.push(webView.screen(signIn.page.url, signIn.sourceName, sourceId, headers = emptyMap()))
                }
            },
        )
    }
}
