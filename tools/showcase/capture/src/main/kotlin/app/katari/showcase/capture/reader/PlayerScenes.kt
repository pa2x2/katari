@file:Suppress("RETURN_VALUE_NOT_USED_COERCION")

package app.katari.showcase.capture.reader

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.ShowcaseDevice.appId
import app.katari.showcase.capture.ShowcaseDevice.awaitGone
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.device
import app.katari.showcase.capture.ShowcaseDevice.fail
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.settle
import app.katari.showcase.capture.ShowcaseDevice.shell
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.openEntry
import app.katari.showcase.capture.openProfile
import org.junit.Test
import org.junit.runner.RunWith

@Suppress("RETURN_VALUE_NOT_USED")
@RunWith(AndroidJUnit4::class)
class PlayerScenes {
    /**
     * Sintel paused on the cliff at sunset. Neither a tap on the timeline nor a pause lands on the same frame twice, so
     * the open player is sent the benchmark build's paused-start extra, which seeks it there exactly and pauses it. The
     * extra also shows the controls once that frame is up and keeps them up until they are next used, as they hide by
     * themselves sooner than the still is taken.
     */
    @Test
    fun player() = onShot { capture("player") }

    /** The player's settings over the same frame, with another quality picked and waiting to be applied. */
    @Test
    fun settings() = onShot {
        tap(By.desc("Settings"))
        // The panel opens at Playback; the qualities are on the Source tab's own page.
        tap(By.text("Source"))
        tap(By.text("Change source"))
        tap(By.text(OTHER_QUALITY))
        find(By.text("Apply"))
        capture("player-settings")
    }

    /** Runs [block] in the landscape player, paused on the shot with its controls showing. */
    private fun onShot(block: () -> Unit) {
        openProfile("Personal")
        openEntry("Sintel")
        // The episode row's other text changes with how much of it was watched.
        tap(By.textStartsWith("9/27/10"))
        find(By.pkg(appId).clazz("android.view.SurfaceView"))
        device.setOrientationLandscape()
        try {
            settle()
            // The controls show as the player opens and stay while it loads. Once they have hidden, only the paused start
            // brings them back, and only with the frame up: a paused player shows Play while it loads, which on a CI
            // runner's emulator decoding the film in software takes seconds after the seek.
            awaitGone(By.desc("Settings"), BUFFERING_TIMEOUT_MS)
            // The player is not exported, which the pipeline's root shell may start anyway; it is open already, so it
            // takes the intent as a new one.
            val started = shell("am start -n $appId/$PLAYER --el paused_start_position_ms $SHOT_MS")
            if ("Error" in started) fail(started)
            // Nothing touches the screen from here on: a tap is a use of the controls, which ends the paused start's
            // hold on them, and one landing as they show hides them.
            // The panel shows the time played at the timeline's start and the length at its end.
            find(By.text(SHOT_TIME), BUFFERING_TIMEOUT_MS)
            find(By.desc("Play"), BUFFERING_TIMEOUT_MS)
            block()
        } finally {
            device.setOrientationNatural()
        }
    }

    private companion object {
        const val PLAYER = "eu.kanade.tachiyomi.ui.video.player.VideoPlayerActivity"
        const val SHOT_MS = 691_169L
        const val SHOT_TIME = "11:31"

        // A version of the film the showcase extension offers besides the one playing, which it never fetches.
        const val OTHER_QUALITY = "480p"
        const val BUFFERING_TIMEOUT_MS = 2 * 60_000L
    }
}
