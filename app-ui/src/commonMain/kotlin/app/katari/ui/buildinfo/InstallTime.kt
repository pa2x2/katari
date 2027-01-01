package app.katari.ui.buildinfo

import kotlin.time.Instant

/** When the app was installed on this device; updates don't change it. Each platform's graph reads it from the system. */
data class InstallTime(val instant: Instant)
