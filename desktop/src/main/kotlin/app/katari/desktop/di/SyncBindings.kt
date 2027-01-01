package app.katari.desktop.di

import app.katari.core.common.platform.ThisDevice
import app.katari.desktop.sync.DesktopInstantSyncSetup
import app.katari.desktop.sync.DesktopSyncBackgroundAccess
import app.katari.desktop.sync.DesktopThisDevice
import app.katari.sync.client.trigger.SyncBackgroundAccess
import app.katari.sync.ui.instant.InstantSyncSetup
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

@BindingContainer
interface SyncBindings {
    @Binds
    val DesktopSyncBackgroundAccess.syncBackgroundAccess: SyncBackgroundAccess

    @Binds
    val DesktopThisDevice.thisDevice: ThisDevice

    @Binds
    val DesktopInstantSyncSetup.instantSyncSetup: InstantSyncSetup
}
