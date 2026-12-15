package app.katari.image.enhancement.provider.sdwebui.protocol

import app.katari.translation.provider.server.call.ServerJsonCalls
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Stable Diffusion WebUI's API (A1111 and Forge), which it serves when started with `--api`. With `--api-auth` it asks
 * for a sign-in, [signIn] as `user:password`.
 */
internal class SdWebUiClient(
    httpClient: OkHttpClient,
    private val endpoint: HttpUrl,
    signIn: String?,
) {
    private val calls = ServerJsonCalls(httpClient)
    private val authorization = signIn?.let {
        Credentials.basic(it.substringBefore(':'), it.substringAfter(':', ""), Charsets.UTF_8)
    }

    /** The upscalers that run a model: plain resizes are left out, and LDSR too, which invents detail and text. */
    suspend fun upscalers(): List<SdWebUiUpscaler> =
        calls.answer<List<SdWebUiUpscaler>>(request("sdapi/v1/upscalers").build()).filter { it.name !in NOT_MODELS }

    private fun request(path: String): Request.Builder = Request.Builder()
        .url(endpoint.resolve(path) ?: error("Not a path: $path"))
        .apply { authorization?.let { header("Authorization", it) } }

    private companion object {
        val NOT_MODELS = setOf("None", "Lanczos", "Nearest", "LDSR")
    }
}
