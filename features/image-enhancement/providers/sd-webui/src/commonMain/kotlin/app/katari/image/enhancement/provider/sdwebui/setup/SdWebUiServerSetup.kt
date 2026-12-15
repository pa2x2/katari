package app.katari.image.enhancement.provider.sdwebui.setup

import app.katari.image.enhancement.api.server.ImageEnhancementServerConnection
import app.katari.image.enhancement.spi.server.ImageEnhancementServerSetup
import app.katari.translation.provider.server.ServerConnectionConfiguration
import app.katari.translation.provider.server.setup.ServerSetupDestination
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

internal class SdWebUiServerSetup(
    private val configuration: ServerConnectionConfiguration,
    private val destination: ServerSetupDestination,
) : ImageEnhancementServerSetup {
    override val connection: Flow<ImageEnhancementServerConnection?> = configuration.changes().map {
        configuration.endpoint?.let { endpoint ->
            ImageEnhancementServerConnection(
                address = endpoint.toString().substringAfter("://").trimEnd('/'),
                tested = configuration.isInitiallyVerified,
            )
        }
    }.distinctUntilChanged()

    // Every platform has somewhere to show it, unless its setup screen is missing from the build
    override suspend fun open() {
        if (!destination.open(SdWebUiSetupScreen())) {
            logcat(LogPriority.ERROR) {
                "Stable Diffusion WebUI setup not shown"
            }
        }
    }
}
