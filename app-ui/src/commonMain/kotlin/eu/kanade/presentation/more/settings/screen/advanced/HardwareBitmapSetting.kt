package eu.kanade.presentation.more.settings.screen.advanced

import androidx.compose.runtime.Composable
import app.katari.core.common.platform.OptionalPlatformFacility
import eu.kanade.presentation.more.settings.Preference

/**
 * The largest page the manga reader decodes into a hardware bitmap, which the advanced settings offer among the reader
 * settings.
 */
@OptionalPlatformFacility
interface HardwareBitmapSetting {
    /** The row; null where the device has no more than one size to choose. */
    @Composable
    fun preferenceItem(): Preference.PreferenceItem<out Any, out Any>?
}
