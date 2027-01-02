package app.katari.entry.interactions.player

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.viewer.window.ViewerNavigation
import app.katari.entry.interactions.viewer.window.ViewerWindow
import kotlinx.coroutines.flow.StateFlow

/** The anime player, the same on every platform, which the platform's [AnimePlayerDestination] shows. */
interface AnimePlayer {
    /**
     * The player for [request], leaving through [navigation]. It fills either [window], a window of its own that is the
     * device's whole screen, or its place in the app's window, [stage].
     */
    @Composable
    fun Content(
        request: AnimePlayerRequest,
        navigation: ViewerNavigation,
        window: ViewerWindow?,
        stage: AnimePlayerStage?,
    )
}

/**
 * The player's place in the app's own window, for a platform that gives the player none. The player stays composed while
 * a screen it opened, such as its settings, covers it, and pauses then; in picture-in-picture it plays on in a window of
 * its own.
 */
interface AnimePlayerStage {
    /** Backed by snapshot state. */
    val placement: AnimePlayerPlacement

    /**
     * True while the app's window is hidden, as in the tray, which pauses the player outside picture-in-picture. A flow,
     * since a hidden window's content doesn't recompose.
     */
    val windowHidden: StateFlow<Boolean>

    /** Moves the player into its picture-in-picture window; the app's window goes back to the screen under it. */
    fun enterPictureInPicture()

    /**
     * Brings the player back from picture-in-picture to fill the app's window, over whatever that shows now, and the
     * window forward. Called while the player fills the window, it only brings the window forward.
     */
    fun bringToMainWindow()
}

/** Where a player in the app's window shows. */
enum class AnimePlayerPlacement {
    /** Filling the window. */
    Window,

    /** Under a screen it opened, such as its settings: neither drawn nor given input. */
    Covered,

    /** In its picture-in-picture window, the app's window showing other screens. */
    PictureInPicture,
}
