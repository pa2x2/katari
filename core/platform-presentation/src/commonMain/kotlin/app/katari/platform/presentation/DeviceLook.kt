package app.katari.platform.presentation

import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.icons.platformsymbols.PlatformSymbols
import app.katari.icons.platformsymbols.rounded.Computer
import app.katari.icons.platformsymbols.rounded.ComputerCancel
import app.katari.icons.platformsymbols.rounded.DisplaySettings
import app.katari.icons.platformsymbols.rounded.MobileGear
import app.katari.icons.platformsymbols.rounded.PhonelinkErase
import app.katari.icons.platformsymbols.rounded.Smartphone
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/** How the device the app runs on is pictured. */
class DeviceLook(
    val icon: ImageVector,
    /** Marks this device as removed from its account. */
    val removedIcon: ImageVector,
    /** Pictures the reading mode that follows the reader's default. */
    val defaultReadingModeIcon: ImageVector,
    /** Says once what the mark after a setting's title is, which is [icon] or a cloud, and how its sync choice opens. */
    val syncMarkHint: StringResource,
)

internal val PhoneLook = DeviceLook(
    icon = PlatformSymbols.Rounded.Smartphone,
    removedIcon = PlatformSymbols.Rounded.PhonelinkErase,
    defaultReadingModeIcon = PlatformSymbols.Rounded.MobileGear,
    syncMarkHint = MR.strings.sync_mark_hint_phone,
)

internal val ComputerLook = DeviceLook(
    icon = PlatformSymbols.Rounded.Computer,
    removedIcon = PlatformSymbols.Rounded.ComputerCancel,
    defaultReadingModeIcon = PlatformSymbols.Rounded.DisplaySettings,
    syncMarkHint = MR.strings.sync_mark_hint_computer,
)
