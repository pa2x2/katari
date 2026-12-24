package app.katari.translation.provider.libretranslate.protocol

import app.katari.translation.provider.server.call.ServerCallException
import app.katari.translation.provider.server.call.ServerCallFailure
import app.katari.translation.provider.server.call.ServerJsonCalls
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

internal interface LibreTranslateService {
    suspend fun languages(): List<LibreTranslateLanguage>

    /** What [text] reads in [target], or null when the server answered without a translation of it. */
    suspend fun translate(
        text: String,
        source: String,
        target: String,
    ): String?
}

internal class LibreTranslateHttpClient(
    httpClient: OkHttpClient,
    private val endpoint: HttpUrl,
    private val apiKey: String? = null,
) : LibreTranslateService {
    private val calls = ServerJsonCalls(httpClient, retries = BUSY_RETRIES)

    override suspend fun languages(): List<LibreTranslateLanguage> {
        val request = Request.Builder()
            .url(endpoint.newBuilder().addPathSegment("languages").build())
            .get()
            .build()
        val response = calls.answer<List<LibreTranslateLanguageResponse>>(request)
        return try {
            response.map { language ->
                LibreTranslateLanguage(
                    code = language.code,
                    name = language.name,
                    targets = language.targets.toSet(),
                )
            }
        } catch (_: IllegalArgumentException) {
            throw ServerCallException(ServerCallFailure.InvalidAnswer)
        }
    }

    override suspend fun translate(
        text: String,
        source: String,
        target: String,
    ): String? {
        val payload = LibreTranslateRequest(
            q = text,
            source = source,
            target = target,
            apiKey = apiKey,
        )
        val request = Request.Builder()
            .url(endpoint.newBuilder().addPathSegment("translate").build())
            .post(calls.body(payload))
            .build()
        return calls.answer<LibreTranslateResponse>(request)
            .translatedText
            .takeIf(String::isNotBlank)
    }

    private companion object {
        /** A server limits how often it is asked, and a chapter asks once for every speech bubble. */
        const val BUSY_RETRIES = 3
    }
}
