package app.katari.desktop.appearance

import app.katari.core.common.platform.LinuxApi
import app.katari.presentation.kit.theme.SystemReducedMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Linux: the `reduced-motion` the XDG desktop portal publishes, followed as it changes. */
@LinuxApi
class PortalReducedMotion(settings: PortalSettings, scope: CoroutineScope) : SystemReducedMotion {
    override val prefersReducedMotion: StateFlow<Boolean> = settings.appearance(REDUCED_MOTION_KEY).let { value ->
        value.map(::prefersReducedMotion).stateIn(scope, SharingStarted.Eagerly, prefersReducedMotion(value.value))
    }

    // gdbus prints the value as `uint32 N` inside a variant; 1 asks for reduced motion and 0 states no preference
    private fun prefersReducedMotion(value: String?): Boolean =
        value?.let { UINT32_VALUE.find(it) }?.groupValues?.get(1)?.toIntOrNull() == 1

    private companion object {
        const val REDUCED_MOTION_KEY = "reduced-motion"
        val UINT32_VALUE = Regex("""uint32 (\d+)""")
    }
}
