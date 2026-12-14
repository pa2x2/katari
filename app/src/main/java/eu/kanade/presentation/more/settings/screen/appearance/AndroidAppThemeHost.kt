package eu.kanade.presentation.more.settings.screen.appearance

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.system.DeviceUtil
import eu.kanade.tachiyomi.util.system.isDynamicColorAvailable

@Inject
class AndroidAppThemeHost : AppThemeHost {
    override val isDynamicColorAvailable: Boolean
        get() = DeviceUtil.isDynamicColorAvailable
}
