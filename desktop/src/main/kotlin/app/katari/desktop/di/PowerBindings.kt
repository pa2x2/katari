package app.katari.desktop.di

import app.katari.core.metro.AppCoroutineScope
import app.katari.core.platform.power.PowerSource
import app.katari.core.platform.power.ScreenIdleInhibitor
import app.katari.desktop.system.DesktopSystem
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope

@BindingContainer
object PowerBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun powerSource(system: DesktopSystem, @AppCoroutineScope scope: CoroutineScope): PowerSource =
        system.powerSource(scope)

    @Provides
    @SingleIn(AppScope::class)
    fun screenIdleInhibitor(system: DesktopSystem): ScreenIdleInhibitor = system.screenIdleInhibitor()
}
