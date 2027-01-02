package app.katari.model.engine.nets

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
    fun nets(compute: ModelComputePolicy, release: NcnnNetRelease): NcnnNets =
        NcnnNets(compute, release).also { release.start(it::releaseAll) }
}
