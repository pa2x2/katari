@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture.translation

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import app.katari.showcase.capture.ShowcaseDevice.capture
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.ShowcaseDevice.whileRedrawn
import app.katari.showcase.capture.byText
import app.katari.showcase.capture.openEntry
import app.katari.showcase.capture.openProfile
import app.katari.showcase.capture.openSettings
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.i18n.*

/** Where translation is set up: the engine, text recognition for each language, and what chapters still need. */
@RunWith(AndroidJUnit4::class)
class TranslationSettingsScenes {
    @Test
    fun engines() {
        openProfile("Personal")
        openSettings(MR.strings.translation_title)
        // The engine in use, named below the playground's languages, opens the list of engines.
        tap(By.text("Offline Translator"))
        find(By.text("LibreTranslate Server"))
        capture("translation-engines")
    }

    /** Japanese, which setup downloaded models for, beside the languages whose models would download on first use. */
    @Test
    fun recognitionLanguages() {
        openProfile("Personal")
        openSettings(MR.strings.text_recognition_title)
        tap(byText(MR.strings.languages))
        find(By.text("Japanese manga"))
        capture("text-recognition")
    }

    /** The Family profile has set nothing up for translation, so the sheet lists what is missing. */
    @Test
    fun beforeTranslating() {
        openProfile("Family")
        openEntry("Pepper&Carrot")
        whileRedrawn { find(By.text("The Wish")).longClick() }
        tap(byText(MR.strings.label_more))
        tap(byText(MR.strings.action_translate))
        find(byText(MR.strings.chapter_translation_setup_title))
        capture("before-translating")
    }
}
