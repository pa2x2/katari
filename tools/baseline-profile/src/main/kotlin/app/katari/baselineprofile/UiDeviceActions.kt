package app.katari.baselineprofile

import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

internal fun UiDevice.waitAndClick(by: BySelector) {
    checkNotNull(wait(Until.findObject(by), 60_000)) { "Nothing matched $by" }.click()
}
