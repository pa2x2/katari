package app.katari.image.enhancement.provider.sdwebui

import app.katari.image.enhancement.provider.sdwebui.catalog.SdWebUiCatalog
import app.katari.image.enhancement.provider.sdwebui.connection.SdWebUiConnection
import app.katari.image.enhancement.provider.sdwebui.setup.SdWebUiServerSetup
import app.katari.image.enhancement.spi.contribution.ImageEnhancementProviderContribution
import app.katari.image.enhancement.spi.contribution.ImageEnhancementProviderSource
import app.katari.translation.provider.server.SecretStore
import app.katari.translation.provider.server.setup.ServerSetupDestination
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.ElementsIntoSet
import dev.zacsweers.metro.Provides

@ContributesTo(AppScope::class)
@BindingContainer
object SdWebUiBindings {
    // Without a store for its sign-in, the provider is not offered.
    @Provides
    @ElementsIntoSet
    internal fun provider(
        connection: SdWebUiConnection,
        secrets: SecretStore,
        setupDestination: ServerSetupDestination,
    ): Set<ImageEnhancementProviderSource> {
        if (!secrets.isAvailable) return emptySet()
        return setOf(
            ImageEnhancementProviderSource(
                ImageEnhancementProviderContribution(
                    provider = SdWebUiCatalog.provider,
                    steps = emptyList(),
                    server = SdWebUiServerSetup(connection.configuration, setupDestination),
                    order = SD_WEBUI_ORDER,
                ),
            ),
        )
    }
}

// After the on-device models and the user's own
private const val SD_WEBUI_ORDER = 2
