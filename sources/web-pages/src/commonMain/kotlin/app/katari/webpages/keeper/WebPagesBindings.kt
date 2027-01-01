package app.katari.webpages.keeper

import app.katari.core.metro.AppCoroutineScope
import app.katari.profiles.core.ProfileStore
import app.katari.webpages.host.HostPages
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.webpage.WebPages
import kotlinx.coroutines.CoroutineScope

@ContributesTo(AppScope::class)
@BindingContainer
object WebPagesBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun webPages(
        hostPages: HostPages,
        limits: WebPageLimits,
        profiles: ProfileStore,
        @AppCoroutineScope scope: CoroutineScope,
    ): WebPages = WebPageKeeper(hostPages, limits, activeProfileId = { profiles.currentProfileId }, scope)
}
