package app.katari.ui.viewer.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.katari.entry.interactions.player.AnimePlayerPlacement
import app.katari.entry.interactions.player.AnimePlayerRequest
import app.katari.entry.interactions.player.AnimePlayerStage
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.tachiyomi.ui.base.lifecycle.AppScreenLifecycleOwner
import kotlinx.coroutines.flow.StateFlow

/**
 * One visit to the player, from opening [request]'s episode, from a screen of [navigator], until the player closes.
 * Its ViewModels and lifecycle are its own ([lifecycle]) rather than its screen's, since it leaves the navigation while
 * it plays in picture-in-picture.
 */
internal class AnimePlayerVisit(
    val request: AnimePlayerRequest,
    val navigator: Navigator,
    override val windowHidden: StateFlow<Boolean>,
    private val bringWindowForward: () -> Unit,
) : AnimePlayerStage {
    /** The player's screen in [navigator] while the player is in the main window; null in picture-in-picture. */
    var screen by mutableStateOf<AnimePlayerScreen?>(AnimePlayerScreen())
        private set

    var inPictureInPicture by mutableStateOf(false)
        private set

    val lifecycle: AppScreenLifecycleOwner = AppScreenLifecycleOwner.detached()

    private var ended = false

    override val placement: AnimePlayerPlacement
        get() = when {
            inPictureInPicture -> AnimePlayerPlacement.PictureInPicture
            screen != null && navigator.lastItem === screen -> AnimePlayerPlacement.Window
            else -> AnimePlayerPlacement.Covered
        }

    override fun enterPictureInPicture() {
        if (ended || inPictureInPicture) return
        inPictureInPicture = true
        leaveNavigation()
    }

    override fun bringToMainWindow() {
        if (ended) return
        if (inPictureInPicture) {
            val screen = AnimePlayerScreen()
            this.screen = screen
            inPictureInPicture = false
            navigator.push(screen)
        }
        bringWindowForward()
    }

    fun end() {
        ended = true
        leaveNavigation()
    }

    /** Takes the player's [screen] out of [navigator], wherever in it the screen is. */
    private fun leaveNavigation() {
        val screen = screen ?: return
        this.screen = null
        when {
            navigator.lastItem === screen -> navigator.pop()
            screen in navigator.items -> navigator.replaceAll(navigator.items.filter { it !== screen })
        }
    }
}
