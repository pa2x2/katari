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

// After the image providers, which keep their places in the image settings
private const val ORDER = 10
