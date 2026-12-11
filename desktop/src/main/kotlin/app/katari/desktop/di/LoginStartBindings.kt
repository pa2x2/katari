package app.katari.desktop.di

import app.katari.core.common.platform.DesktopOperatingSystem
import app.katari.core.common.platform.LinuxApi
import app.katari.desktop.autostart.DesktopLoginStart
import app.katari.desktop.autostart.XdgAutostart
import app.katari.desktop.storage.DesktopDirectories
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides

@BindingContainer
object LoginStartBindings {
    @Provides
    @OptIn(LinuxApi::class)
    internal fun desktopLoginStart(
        operatingSystem: DesktopOperatingSystem,
        directories: DesktopDirectories,
    ): DesktopLoginStart = when (operatingSystem) {
        DesktopOperatingSystem.LINUX -> XdgAutostart(directories.autostart)
    }
}
