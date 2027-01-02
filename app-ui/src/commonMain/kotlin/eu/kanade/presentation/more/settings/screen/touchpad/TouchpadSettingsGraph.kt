package eu.kanade.presentation.more.settings.screen.touchpad

import dev.zacsweers.metro.OptionalBinding

/** Graph entry points of the touchpad settings. */
interface TouchpadSettingsGraph {
    @OptionalBinding
    val touchpadSettings: TouchpadSettings? get() = null
}
