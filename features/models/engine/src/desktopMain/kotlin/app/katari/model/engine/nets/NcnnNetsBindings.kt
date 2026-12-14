package app.katari.model.engine.nets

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
    fun nets(): NcnnNets {
        lateinit var nets: NcnnNets
        val release = NcnnNetIdleRelease { nets.releaseAll() }
        nets = NcnnNets(gpu = true, onInUseChanged = release::onInUseChanged)
        return nets
    }
}
