package app.katari.desktop.di

import app.katari.core.common.platform.DesktopOperatingSystem
import app.katari.core.common.platform.LinuxApi
import app.katari.desktop.tray.DesktopTray
import app.katari.desktop.tray.StatusNotifierItem
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides

@BindingContainer
object TrayBindings {
    @Provides
    @OptIn(LinuxApi::class)
    internal fun desktopTray(operatingSystem: DesktopOperatingSystem): DesktopTray = when (operatingSystem) {
        DesktopOperatingSystem.LINUX -> DesktopTray(::StatusNotifierItem)
    }
}
