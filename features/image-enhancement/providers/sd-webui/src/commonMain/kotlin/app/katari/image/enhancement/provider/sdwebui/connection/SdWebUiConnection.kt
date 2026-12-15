package app.katari.image.enhancement.provider.sdwebui.connection

import app.katari.core.metro.AppCoroutineScope
import app.katari.image.enhancement.provider.sdwebui.protocol.SdWebUiClient
import app.katari.image.enhancement.provider.sdwebui.upscaler.SdWebUiUpscalerList
import app.katari.translation.provider.server.SecretStore
import app.katari.translation.provider.server.ServerConnectionConfiguration
import app.katari.translation.provider.server.ServerConnectionId
import app.katari.translation.provider.server.ServerConnectionPreferenceStores
import app.katari.translation.provider.server.ServerLocalNetworkGuard
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * The Stable Diffusion WebUI server that upscales pages and its setup screen configures, and the upscalers it listed.
 * The API key of the connection is the server's sign-in, `user:password` as its `--api-auth` option takes it.
 */
@SingleIn(AppScope::class)
@Inject
internal class SdWebUiConnection(
    preferenceStores: ServerConnectionPreferenceStores,
    secrets: SecretStore,
    localNetworkGuard: ServerLocalNetworkGuard,
    @AppCoroutineScope scope: CoroutineScope,
) {
    val configuration = ServerConnectionConfiguration(ID, preferenceStores, secrets)
    val upscalers = SdWebUiUpscalerList(preferenceStores.store(ID), scope)
    private val httpClient = localNetworkGuard.guard(HTTP_CLIENT)

    fun client(endpoint: HttpUrl, signIn: String?) = SdWebUiClient(httpClient, endpoint, signIn)

    private companion object {
        val ID = ServerConnectionId(
            preferencesName = "image-enhancement.sd-webui",
            apiKeyAlias = "katari.image-enhancement.sd-webui.sign-in",
            apiKeyLabel = "Katari: Stable Diffusion WebUI sign-in",
        )

        // The server runs one image at a time, so a page waits behind whatever it is generating.
        val HTTP_CLIENT: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
