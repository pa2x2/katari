package app.katari.model.engine.nets

import android.app.Application
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@ContributesTo(AppScope::class)
@BindingContainer
object NcnnNetsBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun nets(application: Application): NcnnNets = NcnnNets(gpu = false).also { nets ->
        application.registerComponentCallbacks(NcnnNetMemoryRelease(nets))
    }
}
