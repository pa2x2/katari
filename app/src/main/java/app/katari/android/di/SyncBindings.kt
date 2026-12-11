package app.katari.android.di

import app.katari.android.sync.AndroidInstantSyncSetup
import app.katari.android.sync.AndroidSyncBackgroundWork
import app.katari.android.sync.AndroidThisDevice
import app.katari.core.common.platform.ThisDevice
import app.katari.sync.client.trigger.SyncBackgroundWork
import app.katari.sync.ui.instant.InstantSyncSetup
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

@BindingContainer
interface SyncBindings {
    @Binds
    val AndroidSyncBackgroundWork.syncBackgroundWork: SyncBackgroundWork

    @Binds
    val AndroidThisDevice.thisDevice: ThisDevice

    @Binds
    val AndroidInstantSyncSetup.instantSyncSetup: InstantSyncSetup
}
