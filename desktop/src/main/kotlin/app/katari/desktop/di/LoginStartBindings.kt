package app.katari.desktop.di

import app.katari.desktop.autostart.DesktopLoginStart
import app.katari.desktop.system.DesktopSystem
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides

@BindingContainer
object LoginStartBindings {
    @Provides
    fun desktopLoginStart(system: DesktopSystem): DesktopLoginStart = system.loginStart()
}
