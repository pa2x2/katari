package app.katari.desktop.di

import app.katari.core.common.platform.DesktopOperatingSystem
import app.katari.desktop.autostart.DesktopLoginStart
import app.katari.desktop.autostart.XdgAutostart
import app.katari.desktop.storage.DesktopDirectories
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides

@BindingContainer
object LoginStartBindings {
    @Provides
    internal fun desktopLoginStart(
        operatingSystem: DesktopOperatingSystem,
        directories: DesktopDirectories,
    ): DesktopLoginStart = when (operatingSystem) {
        DesktopOperatingSystem.LINUX -> XdgAutostart(directories.autostart)
    }
}
