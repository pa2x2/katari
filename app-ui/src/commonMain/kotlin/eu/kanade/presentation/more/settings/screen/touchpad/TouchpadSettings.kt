package eu.kanade.presentation.more.settings.screen.touchpad

import androidx.compose.runtime.Composable
import app.katari.core.common.platform.OptionalPlatformFacility
import eu.kanade.presentation.more.settings.Preference

/**
 * The Touchpad page of a platform that reads touchpads itself, rather than being handed their swipes as touches, as
 * Android is.
 */
@OptionalPlatformFacility
interface TouchpadSettings {
    @Composable
    fun preferences(): List<Preference>
}
