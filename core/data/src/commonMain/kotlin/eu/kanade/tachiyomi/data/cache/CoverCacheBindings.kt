package eu.kanade.tachiyomi.data.cache

import app.katari.core.metro.AppCoroutineScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope

@ContributesTo(AppScope::class)
@BindingContainer
object CoverCacheBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun coverCache(@AppCoroutineScope scope: CoroutineScope, directories: CoverCacheDirectories): CoverCache =
        CoverCache(scope, directories)
}
