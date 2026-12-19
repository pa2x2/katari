package app.katari.entry.interactions.source

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * Calls [onSignedIn] once the person comes back from a source's sign-in page, so what failed loads again. Call the
 * returned function as the page opens. Coming back is the screen resuming: a page opened over it pauses it, and a
 * page that replaced it brings it back into composition, which resumes it as well.
 */
@Composable
fun rememberSourceSignInReturn(onSignedIn: () -> Unit): () -> Unit {
    val signingIn = rememberSaveable { mutableStateOf(false) }
    val currentOnSignedIn by rememberUpdatedState(onSignedIn)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (signingIn.value) {
            signingIn.value = false
            currentOnSignedIn()
        }
    }
    return remember(signingIn) { { signingIn.value = true } }
}

/**
 * Opens a source's [EntrySignInPage] with [openWebView] and calls [onSignedIn] once the person comes back, as
 * [rememberSourceSignInReturn] does. Null where [openWebView] is: signing in in a browser doesn't reach the app.
 */
@Composable
fun rememberEntrySignIn(
    openWebView: ((EntrySignInPage) -> Unit)?,
    onSignedIn: () -> Unit,
): ((EntrySignInPage) -> Unit)? {
    val startSignIn = rememberSourceSignInReturn(onSignedIn)
    val currentOpenWebView by rememberUpdatedState(openWebView)
    val opens = openWebView != null
    return remember(opens, startSignIn) {
        if (opens) {
            { signIn ->
                currentOpenWebView?.let { open ->
                    startSignIn()
                    open(signIn)
                }
            }
        } else {
            null
        }
    }
}
