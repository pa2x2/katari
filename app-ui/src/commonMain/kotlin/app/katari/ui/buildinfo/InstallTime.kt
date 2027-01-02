package app.katari.ui.buildinfo

import app.katari.core.common.platform.PlatformFacility
import kotlin.time.Instant

/** When the app was installed on this device; updates don't change it. Each platform's graph reads it from the system. */
@PlatformFacility
data class InstallTime(val instant: Instant)
