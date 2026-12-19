package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import app.katari.entry.interactions.source.EntrySignInPage
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerProblem

/** Opens a source's sign-in page, where the player's host has a web view; provided around the player's screens. */
internal val LocalVideoPlayerSignIn = staticCompositionLocalOf<((EntrySignInPage) -> Unit)?> { null }

/** Opens the sign-in page [VideoPlayerProblem.signIn] asks for; null when it asks for none or there's nowhere to sign in. */
@Composable
internal fun VideoPlayerProblem.signInAction(): (() -> Unit)? {
    val page = signIn ?: return null
    val open = LocalVideoPlayerSignIn.current ?: return null
    return { open(page) }
}
