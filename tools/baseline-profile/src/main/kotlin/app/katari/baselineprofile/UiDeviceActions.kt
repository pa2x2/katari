package app.katari.baselineprofile

import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

internal fun UiDevice.waitAndClick(by: BySelector) {
    checkNotNull(wait(Until.findObject(by), 60_000)) { "Nothing matched $by" }.click()
}

/**
 * Runs [block] with animations off, then sets them back as they were. An emulator without a GPU draws them on the
 * processor, where one that keeps moving takes the time of the work it stands for.
 */
internal fun UiDevice.withoutAnimations(block: () -> Unit) {
    val scale = executeShellCommand("settings get global $ANIMATION_SCALE").trim()
    executeShellCommand("settings put global $ANIMATION_SCALE 0")
    try {
        block()
    } finally {
        // "null" is how the command prints a setting never made
        if (scale == "null") {
            executeShellCommand("settings delete global $ANIMATION_SCALE")
        } else {
            executeShellCommand("settings put global $ANIMATION_SCALE $scale")
        }
    }
}

private const val ANIMATION_SCALE = "animator_duration_scale"
