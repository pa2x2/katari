@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.reader

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.byDescription
import app.katari.showcase.capture.byText
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.i18n.*

@RunWith(AndroidJUnit4::class)
class PlayerScenes {
    @Test
    fun player() = onSintelShot { capture("player") }

    /** The player's settings over the same frame, with another quality picked and waiting to be applied. */
    @Test
    fun settings() = onSintelShot {
        tap(byDescription(MR.strings.label_settings))
        // The panel opens at Playback; the qualities are on the Source tab's own page.
        tap(byText(MR.strings.viewer_settings_source))
        tap(byText(MR.strings.anime_playback_change_source))
        tap(By.text(OTHER_QUALITY))
        find(byText(MR.strings.action_apply))
        capture("player-settings")
    }

    private companion object {
        // A version of the film the showcase extension offers besides the one playing, which it never fetches.
        const val OTHER_QUALITY = "480p"
    }
}
