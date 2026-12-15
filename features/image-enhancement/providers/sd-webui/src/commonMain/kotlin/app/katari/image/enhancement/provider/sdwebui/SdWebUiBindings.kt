package app.katari.image.enhancement.provider.sdwebui

import app.katari.core.metro.AppCoroutineScope
import app.katari.image.enhancement.provider.sdwebui.catalog.SdWebUiCatalog
import app.katari.image.enhancement.provider.sdwebui.connection.SdWebUiConnection
import app.katari.image.enhancement.provider.sdwebui.setup.SdWebUiServerSetup
import app.katari.image.enhancement.spi.contribution.ImageEnhancementProviderSource
import app.katari.translation.provider.server.SecretStore
import app.katari.translation.provider.server.setup.ServerSetupDestination
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.ElementsIntoSet
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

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
        @AppCoroutineScope scope: CoroutineScope,
    ): Set<ImageEnhancementProviderSource> {
        if (!secrets.isAvailable) return emptySet()
        val server = SdWebUiServerSetup(connection, setupDestination)
        val upscalers = connection.upscalers.upscalers
        val contribution = upscalers.map { SdWebUiCatalog.contribution(it, connection, server) }.stateIn(
            scope,
            SharingStarted.Eagerly,
            SdWebUiCatalog.contribution(upscalers.value, connection, server),
        )
        return setOf(ImageEnhancementProviderSource(contribution))
    }
}
