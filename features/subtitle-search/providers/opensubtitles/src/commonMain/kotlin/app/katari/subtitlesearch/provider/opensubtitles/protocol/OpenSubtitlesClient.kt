package app.katari.subtitlesearch.provider.opensubtitles.protocol

import app.katari.domain.app.AppIdentity
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.network.interceptor.rateLimit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import kotlin.time.Duration.Companion.seconds

/**
 * OpenSubtitles' REST API, asked with Katari's consumer key and named as its terms ask: "Katari v<version>".
 *
 * @see <a href="https://opensubtitles.stoplight.io/docs/opensubtitles-api">The API's documentation</a>
 */
@Inject
@SingleIn(AppScope::class)
internal class OpenSubtitlesClient(networkHelper: NetworkHelper, appIdentity: AppIdentity) {
    // The API answers 5 calls a second from one address and 429 above that.
    private val client by lazy {
        networkHelper.client.newBuilder().rateLimit(permits = 5, period = 1.seconds).build()
    }

    private val userAgent = "Katari v${appIdentity.versionName}"

    /**
     * One page of the subtitles [parameters] find. The API redirects a query whose parameters aren't sorted or
     * lowercase to the one that is, so they are sent that way.
     */
    suspend fun search(parameters: Map<String, String>, page: Int, session: OpenSubtitlesSession?): SearchPage {
        val url = "${session?.api ?: API}/subtitles".toHttpUrl().newBuilder().apply {
            val all = if (page > 1) parameters + ("page" to page.toString()) else parameters
            all.toSortedMap().forEach { (name, value) -> addQueryParameter(name, value.lowercase()) }
        }.build()
        return call(request(url, session).get().build()).use { response -> response.read<SearchPage>() }
    }

    /** Where [fileId] can be fetched from, counting against the day's downloads; [session] signs the count to it. */
    suspend fun download(fileId: Long, session: OpenSubtitlesSession?): DownloadAnswer {
        val url = "${session?.api ?: API}/download".toHttpUrl()
        val request = request(url, session)
            .post(JSON.encodeToString(DownloadRequest(fileId)).toRequestBody(JSON_TYPE))
            .build()
        return call(request).use { response ->
            when (response.code) {
                // None left today: the answer still says when more come.
                HTTP_NOT_ACCEPTABLE -> response.read<DownloadAnswer>().copy(link = null)
                else -> response.read()
            }
        }
    }

    suspend fun fetch(link: String): ByteArray = call(Request.Builder().url(link).get().build()).use { response ->
        if (!response.isSuccessful) throw HttpException(response.code)
        withContext(Dispatchers.IO) { response.body.bytes() }
    }

    suspend fun login(username: String, password: String): LoginOutcome {
        val request = request("$API/login".toHttpUrl())
            .post(JSON.encodeToString(LoginRequest(username, password)).toRequestBody(JSON_TYPE))
            .build()
        return call(request).use { response ->
            when (response.code) {
                HTTP_UNAUTHORIZED -> LoginOutcome.WrongCredentials
                HTTP_TOO_MANY_REQUESTS -> LoginOutcome.TooManyAttempts(
                    retryAfterSeconds = response.header("Retry-After")?.toLongOrNull(),
                )
                else -> response.read<LoginAnswer>().let { answer ->
                    LoginOutcome.SignedIn(
                        session = OpenSubtitlesSession(token = answer.token, api = "https://${answer.baseUrl}/api/v1"),
                        allowedDownloads = answer.user.allowedDownloads,
                    )
                }
            }
        }
    }

    suspend fun userInfo(session: OpenSubtitlesSession): UserInfo =
        call(request("${session.api}/infos/user".toHttpUrl(), session).get().build()).use { response ->
            response.read<UserInfoAnswer>().data
        }

    suspend fun logout(session: OpenSubtitlesSession) {
        call(request("${session.api}/logout".toHttpUrl(), session).delete().build()).close()
    }

    private fun request(url: HttpUrl, session: OpenSubtitlesSession? = null) = Request.Builder()
        .url(url)
        .header("Api-Key", CONSUMER_KEY)
        .header("User-Agent", userAgent)
        // Without it the API answers 406 with no body.
        .header("Accept", "*/*")
        .apply { session?.let { header("Authorization", "Bearer ${it.token}") } }

    private suspend fun call(request: Request): Response = client.newCall(request).await()

    private suspend inline fun <reified T> Response.read(): T {
        if (!isSuccessful && code != HTTP_NOT_ACCEPTABLE) throw HttpException(code)
        val body = withContext(Dispatchers.IO) { body.string() }
        return JSON.decodeFromString(body)
    }

    private companion object {
        const val API = "https://api.opensubtitles.com/api/v1"

        /** Katari's consumer key, which OpenSubtitles' terms have every copy of the app send rather than one of its own. */
        const val CONSUMER_KEY = "5yG4DYvoSHn5ZqO0GxkCuojQ5lSlqBLX"

        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_NOT_ACCEPTABLE = 406
        const val HTTP_TOO_MANY_REQUESTS = 429

        val JSON = Json { ignoreUnknownKeys = true }
        val JSON_TYPE = "application/json".toMediaType()
    }
}

/**
 * A sign-in, which lasts a day. Every call made while signed in goes to [api], the account's own address, with the
 * token: a VIP account's address fails calls without it.
 */
internal data class OpenSubtitlesSession(val token: String, val api: String)

internal sealed interface LoginOutcome {
    data class SignedIn(val session: OpenSubtitlesSession, val allowedDownloads: Int) : LoginOutcome
    data object WrongCredentials : LoginOutcome
    data class TooManyAttempts(val retryAfterSeconds: Long?) : LoginOutcome
}
