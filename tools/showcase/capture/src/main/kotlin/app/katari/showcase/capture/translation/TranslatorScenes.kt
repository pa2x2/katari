package app.katari.showcase.capture.translation

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.katari.showcase.capture.HomeTab
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.enterText
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.settle
import app.katari.showcase.capture.ShowcaseDevice.textField
import app.katari.showcase.capture.byDescription
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openTab
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.i18n.*

/** The Translator tab, which the seed puts in the Personal profile's bar, translating a line typed into it. */
@RunWith(AndroidJUnit4::class)
class TranslatorScenes {
    @Test
    fun translator() {
        openProfile("Personal")
        // A tap while the library is still loading after the profile picker is lost.
        settle()
        openTab(HomeTab.Translator)
        // Library fades out under the Translator tab as it opens, its own search field with it, so the field is picked
        // by its label.
        enterText(textField(MR.strings.translator_input_label), RASHOMON_OPENING)
        // Its read-aloud button appears with the translation.
        val _ = find(byDescription(MR.strings.translation_listen_result))
        capture("translator")
    }

    private companion object {
        // The opening of Rashōmon, which the Personal profile has read in the original.
        const val RASHOMON_OPENING = "ある日の暮方の事である。一人の下人が、羅生門の下で雨やみを待っていた。"
    }
}
