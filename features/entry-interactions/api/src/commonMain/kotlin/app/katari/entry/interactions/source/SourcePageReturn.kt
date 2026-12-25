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
 * Calls [onReturned] once the person comes back from a page of a source's site, such as its sign-in page or the page a
 * locked chapter is unlocked on, so what the visit changed loads again. Call the returned function as the page opens.
 * Coming back is the screen resuming: a page opened over it pauses it, and a page that replaced it brings it back into
 * composition, which resumes it as well.
 */
@Composable
fun rememberSourcePageReturn(onReturned: () -> Unit): () -> Unit {
    val visiting = rememberSaveable { mutableStateOf(false) }
    val currentOnReturned by rememberUpdatedState(onReturned)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (visiting.value) {
            visiting.value = false
            currentOnReturned()
        }
    }
    return remember(visiting) { { visiting.value = true } }
}

/**
 * Opens a source's [EntrySignInPage] with [openWebView] and calls [onSignedIn] once the person comes back, as
 * [rememberSourcePageReturn] does. Null where [openWebView] is: signing in in a browser doesn't reach the app.
 */
@Composable
fun rememberEntrySignIn(
    openWebView: ((EntrySignInPage) -> Unit)?,
    onSignedIn: () -> Unit,
): ((EntrySignInPage) -> Unit)? {
    val startSignIn = rememberSourcePageReturn(onSignedIn)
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
