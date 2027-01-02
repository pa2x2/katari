package app.katari.desktop.di

import app.katari.core.common.platform.ThisDevice
import app.katari.desktop.sync.DesktopThisDevice
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

@BindingContainer
interface SyncBindings {
    @Binds
    val DesktopThisDevice.thisDevice: ThisDevice
}
