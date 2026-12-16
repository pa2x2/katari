package app.katari.model.engine.nets

import android.app.Application
import app.katari.model.engine.compute.ModelComputePolicy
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
    fun nets(application: Application, compute: ModelComputePolicy): NcnnNets = NcnnNets(compute).also { nets ->
        application.registerComponentCallbacks(NcnnNetMemoryRelease(nets))
    }
}
