package app.katari.baselineprofile

import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

internal fun UiDevice.waitAndClick(by: BySelector) {
    checkNotNull(wait(Until.findObject(by), 60_000)) { "Nothing matched $by" }.click()
}

/**
 * Runs [block] with animations off. An emulator without a GPU draws them on the processor, where one that keeps moving
 * takes the time of the work it stands for.
 */
internal fun UiDevice.withoutAnimations(block: () -> Unit) = withGlobalSetting("animator_duration_scale", "0", block)

/** Runs [block] with the device's global setting [name] at [value], then sets it back as it was. */
internal fun UiDevice.withGlobalSetting(name: String, value: String, block: () -> Unit) {
    val previous = executeShellCommand("settings get global $name").trim()
    executeShellCommand("settings put global $name $value")
    try {
        block()
    } finally {
        // "null" is how the command prints a setting never made
        if (previous == "null") {
            executeShellCommand("settings delete global $name")
        } else {
            executeShellCommand("settings put global $name $previous")
        }
    }
}
