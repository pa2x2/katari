package app.katari.enhancement.provider.sdwebui.setup

import app.katari.core.common.network.isOnThisDevice
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.server.ImageEnhancementServerConnection
import app.katari.enhancement.provider.sdwebui.catalog.SdWebUiCatalog
import app.katari.enhancement.provider.sdwebui.connection.SdWebUiConnection
import app.katari.enhancement.spi.server.ImageEnhancementServerSetup
import app.katari.translation.provider.server.call.ServerCallException
import app.katari.translation.provider.server.setup.ServerSetupDestination
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

internal class SdWebUiServerSetup(
    private val server: SdWebUiConnection,
    private val destination: ServerSetupDestination,
) : ImageEnhancementServerSetup {
    private val configuration = server.configuration

    override val connection: Flow<ImageEnhancementServerConnection?> = configuration.changes().map {
        configuration.endpoint?.let { endpoint ->
            ImageEnhancementServerConnection(
                address = endpoint.toString().substringAfter("://").trimEnd('/'),
                onThisDevice = endpoint.isOnThisDevice,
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

    override suspend fun acknowledge() {
        configuration.disclosureAccepted = true
    }

    override fun upscalerName(preset: EnhancementPresetId): String? = SdWebUiCatalog.upscalerName(preset)

    // A server that is off keeps the upscalers it listed last
    override suspend fun refresh() {
        val endpoint = configuration.endpoint?.takeIf { configuration.isInitiallyVerified } ?: return
        try {
            server.upscalers.replace(server.client(endpoint, configuration.apiKey).upscalers())
        } catch (error: ServerCallException) {
            logcat(LogPriority.INFO, error) { "Stable Diffusion WebUI's upscalers not refreshed" }
        }
    }
}
