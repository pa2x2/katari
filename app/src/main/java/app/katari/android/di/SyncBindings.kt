package app.katari.android.di

import app.katari.android.sync.AndroidInstantSyncSetup
import app.katari.android.sync.AndroidSyncBackgroundAccess
import app.katari.android.sync.AndroidThisDevice
import app.katari.core.common.platform.ThisDevice
import app.katari.sync.client.trigger.SyncBackgroundAccess
import app.katari.sync.ui.instant.InstantSyncSetup
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

@BindingContainer
interface SyncBindings {
    @Binds
    val AndroidSyncBackgroundAccess.syncBackgroundAccess: SyncBackgroundAccess?

    @Binds
    val AndroidThisDevice.thisDevice: ThisDevice

    @Binds
    val AndroidInstantSyncSetup.instantSyncSetup: InstantSyncSetup?
}
