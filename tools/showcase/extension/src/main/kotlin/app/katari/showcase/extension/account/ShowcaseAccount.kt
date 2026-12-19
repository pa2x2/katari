package app.katari.showcase.extension.account

import app.katari.showcase.extension.catalog.showcaseJson
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.source.entry.SignInRequiredException
import kotlinx.serialization.Serializable
import okhttp3.Headers
import okhttp3.OkHttpClient

/**
 * The content server's account side (tools/showcase/content/showcase-account.ts): its rules, whether the app holds its
 * session cookie, and the signed-in user's follows. A request the server refuses for want of the session asks the app
 * to sign in at the server's sign-in page.
 */
internal class ShowcaseAccount(
    private val baseUrl: String,
    private val client: () -> OkHttpClient,
    private val headers: () -> Headers,
) {
    suspend fun rules(): ShowcaseAccountRules =
        client().newCall(GET("$baseUrl/account/rules.json", headers())).awaitSuccess().use { response ->
            showcaseJson.decodeFromString<ShowcaseAccountRules>(response.body.string())
        }

    /** Throws [SignInRequiredException] unless the app holds the server's session. */
    suspend fun requireSession() {
        client().newCall(GET("$baseUrl/account/session", headers())).await().use { response ->
            if (response.code == UNAUTHORIZED) throw signInRequired()
            check(response.isSuccessful) { "The showcase server answered ${response.code} for its session" }
        }
    }

    /** The ids of the works the signed-in user follows, most recently followed first. */
    suspend fun follows(): List<String> =
        client().newCall(GET("$baseUrl/account/follows.json", headers())).await().use { response ->
            if (response.code == UNAUTHORIZED) throw signInRequired()
            check(response.isSuccessful) { "The showcase server answered ${response.code} for the follows" }
            showcaseJson.decodeFromString<ShowcaseFollows>(response.body.string()).works
        }

    private fun signInRequired() = SignInRequiredException("$baseUrl/account/sign-in")

    private companion object {
        const val UNAUTHORIZED = 401
    }
}

@Serializable
internal data class ShowcaseAccountRules(
    /** Chapters, as `<work id>/<chapter number>`, that open only once signed in. */
    val membersOnly: List<String>,
    /** Feed ids the sources no longer offer. */
    val withdrawnFeeds: List<String>,
)

@Serializable
private data class ShowcaseFollows(val works: List<String>)
