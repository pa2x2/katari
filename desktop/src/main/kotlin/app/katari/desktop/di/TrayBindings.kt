package app.katari.desktop.di

import app.katari.desktop.system.DesktopSystem
import app.katari.desktop.tray.DesktopTray
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides

@BindingContainer
object TrayBindings {
    @Provides
    fun desktopTray(system: DesktopSystem): DesktopTray = system.tray()
}
