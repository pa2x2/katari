package app.katari.codesignin

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.network.withoutSourceHandling
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

/**
 * Signs in to a [CodeSignInService]: asks for a code, waits while the person enters it on the service's page, and
 * keeps the tokens fresh afterwards.
 */
@Inject
@SingleIn(AppScope::class)
class CodeSignIn(network: NetworkHelper) {
    private val http: OkHttpClient by lazy { network.client.withoutSourceHandling() }

    /** A new code for the person to enter. */
    suspend fun requestCode(service: CodeSignInService): SignInCode {
        val answer = post(service.codeUrl) {
            add("client_id", service.clientId)
            add("scope", service.scopes.joinToString(" "))
        }
        answer.error?.let { throw CodeSignInFailure.Refused(it) }
        return SignInCode(
            userCode = answer.userCode ?: throw IOException("The service sent no code"),
            pageUrl = answer.verificationUrl ?: answer.verificationUri ?: throw IOException("The service sent no page"),
            expiresAt = System.currentTimeMillis() + (answer.expiresIn ?: DEFAULT_EXPIRY_SECONDS) * 1000,
            deviceCode = answer.deviceCode ?: throw IOException("The service sent no device code"),
            interval = (answer.interval ?: DEFAULT_INTERVAL_SECONDS).seconds,
        )
    }

    /**
     * Waits until the person allowed or turned down [code], asking the service at the pace it set, and at once
     * whenever [checkNow] emits, such as when the person comes back to the app. A check that can't reach the service
     * is tried again until the code runs out.
     *
     * @throws CodeSignInFailure.Declined, [CodeSignInFailure.Expired] or [CodeSignInFailure.Refused].
     */
    suspend fun awaitGrant(service: CodeSignInService, code: SignInCode, checkNow: Flow<Unit>): SignInGrant {
        var interval = code.interval
        while (true) {
            if (System.currentTimeMillis() >= code.expiresAt) throw CodeSignInFailure.Expired()
            withTimeoutOrNull(interval) { checkNow.first() }
            val answer = try {
                post(service.tokenUrl) {
                    add("client_id", service.clientId)
                    add("client_secret", service.clientSecret)
                    add("device_code", code.deviceCode)
                    add("grant_type", DEVICE_CODE_GRANT)
                }
            } catch (e: IOException) {
                // The app is in the background while the person is on the service's page, where Android may cut its
                // network; the code still works, so a failed check is asked again
                continue
            }
            when (answer.error) {
                null -> return SignInGrant(
                    refreshToken = answer.refreshToken ?: throw IOException("The service sent no refresh token"),
                    access = answer.accessToken(),
                )
                "authorization_pending" -> Unit
                // The service asks to be asked less often, for this code from now on
                "slow_down" -> interval += SLOW_DOWN
                "access_denied" -> throw CodeSignInFailure.Declined()
                "expired_token" -> throw CodeSignInFailure.Expired()
                else -> throw CodeSignInFailure.Refused(answer.error)
            }
        }
    }

    /**
     * A new access token for [refreshToken].
     *
     * @throws CodeSignInFailure.Revoked when the service no longer takes [refreshToken].
     */
    suspend fun refresh(service: CodeSignInService, refreshToken: String): AccessToken {
        val answer = post(service.tokenUrl) {
            add("client_id", service.clientId)
            add("client_secret", service.clientSecret)
            add("refresh_token", refreshToken)
            add("grant_type", "refresh_token")
        }
        return when (answer.error) {
            null -> answer.accessToken()
            "invalid_grant" -> throw CodeSignInFailure.Revoked()
            else -> throw CodeSignInFailure.Refused(answer.error)
        }
    }

    /** Gives [token] back, so the service drops the app's access; an access token or a refresh token. */
    suspend fun revoke(service: CodeSignInService, token: String) {
        val request = Request.Builder().url(service.revokeUrl).post(FormBody.Builder().add("token", token).build())
        http.newCall(request.build()).await().close()
    }

    private suspend fun post(url: HttpUrl, form: FormBody.Builder.() -> Unit): Answer {
        val request = Request.Builder().url(url).post(FormBody.Builder().apply(form).build()).build()
        // Errors come with a status of 400 or 428 and a body that names them, so the body is read whatever the status
        val body = http.newCall(request).await().use { it.body.string() }
        return try {
            json.decodeFromString<Answer>(body)
        } catch (e: IllegalArgumentException) {
            throw IOException("The service answered with something other than JSON", e)
        }
    }

    private fun Answer.accessToken() = AccessToken(
        value = accessToken ?: throw IOException("The service sent no access token"),
        expiresAt = System.currentTimeMillis() + (expiresIn ?: 0) * 1000,
    )

    @Serializable
    private class Answer(
        val error: String? = null,
        @SerialName("device_code") val deviceCode: String? = null,
        @SerialName("user_code") val userCode: String? = null,
        // Google names it verification_url; the standard, verification_uri
        @SerialName("verification_url") val verificationUrl: String? = null,
        @SerialName("verification_uri") val verificationUri: String? = null,
        @SerialName("expires_in") val expiresIn: Long? = null,
        val interval: Long? = null,
        @SerialName("access_token") val accessToken: String? = null,
        @SerialName("refresh_token") val refreshToken: String? = null,
    )

    private companion object {
        const val DEVICE_CODE_GRANT = "urn:ietf:params:oauth:grant-type:device_code"

        // RFC 8628's defaults where the service leaves them out
        const val DEFAULT_INTERVAL_SECONDS = 5L
        const val DEFAULT_EXPIRY_SECONDS = 1800L
        val SLOW_DOWN = 5.seconds

        val json = Json { ignoreUnknownKeys = true }
    }
}
