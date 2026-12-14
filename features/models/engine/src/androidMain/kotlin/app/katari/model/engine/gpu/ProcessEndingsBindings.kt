package app.katari.model.engine.gpu

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.ContributesTo

@ContributesTo(AppScope::class)
@BindingContainer
interface ProcessEndingsBindings {
    @Binds
    val AndroidProcessEndings.processEndings: ProcessEndings
}
