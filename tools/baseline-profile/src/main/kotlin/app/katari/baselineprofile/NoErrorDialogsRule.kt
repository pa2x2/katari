package app.katari.baselineprofile

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/**
 * Keeps the system's "isn't responding" and "keeps stopping" dialogs off the screen. On CI's slow emulator the home
 * screen can hang while the device starts, and its dialog covers the app: UiAutomator then finds nothing of the app.
 */
class NoErrorDialogsRule : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
            device.withGlobalSetting("hide_error_dialogs", "1") {
                // The setting stops new dialogs only, and one can be open since before the test
                device.executeShellCommand("am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS")
                base.evaluate()
            }
        }
    }
}
