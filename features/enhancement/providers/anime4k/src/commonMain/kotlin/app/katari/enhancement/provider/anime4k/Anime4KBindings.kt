package app.katari.enhancement.provider.anime4k

import app.katari.enhancement.provider.anime4k.catalog.Anime4KCatalog
import app.katari.enhancement.spi.contribution.EnhancementProviderContribution
import app.katari.enhancement.spi.contribution.EnhancementProviderSource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides

@ContributesTo(AppScope::class)
@BindingContainer
object Anime4KBindings {
    @Provides
    @IntoSet
    fun provider(): EnhancementProviderSource = EnhancementProviderSource(
        EnhancementProviderContribution(
            provider = Anime4KCatalog.provider,
            steps = emptyList(),
            presets = Anime4KCatalog.presets,
            order = ORDER,
        ),
    )
}

// With the built-in on-device models, before the upscalers the user adds
private const val ORDER = 1
