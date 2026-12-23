package app.katari.translation.provider.server.setup

import app.katari.translation.api.engine.TranslationEngineProblem
import app.katari.translation.provider.server.ServerEndpointPolicy
import app.katari.translation.provider.server.call.ServerProblems
import kotlinx.coroutines.CancellationException
import okhttp3.HttpUrl

sealed interface ServerSetupResult {
    data object InvalidEndpoint : ServerSetupResult

    data object Ready : ServerSetupResult

    /** The server at [host] can't be used with the key it was tested with. */
    data class Unusable(val host: String, val problem: TranslationEngineProblem) : ServerSetupResult

    data object SaveFailed : ServerSetupResult
}

/**
 * Tests a server connection and saves it either way, remembering whether it passed.
 *
 * [tryOut] asks the server at an endpoint, with an API key, for what translating asks of it, and throws what
 * [problems] tells the meaning of when it doesn't answer.
 */
class ServerSetupCoordinator(
    private val tryOut: suspend (HttpUrl, String?) -> Unit,
    private val problems: ServerProblems,
    private val saveConfiguration: (HttpUrl, String?, Boolean) -> Unit,
) {
    suspend fun saveAndTest(
        endpointText: String,
        apiKeyText: String,
    ): ServerSetupResult {
        val endpoint = ServerEndpointPolicy.validate(endpointText)
            ?: return ServerSetupResult.InvalidEndpoint
        val apiKey = apiKeyText.trim().takeIf(String::isNotEmpty)
        val problem = try {
            tryOut(endpoint, apiKey)
            null
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            problems.of(error, endpoint, apiKey)
        }
        return try {
            // A server whose quota is used up took the key, and translates again without another test
            saveConfiguration(endpoint, apiKey, problem == null || problem == TranslationEngineProblem.QuotaUsedUp)
            problem?.let { ServerSetupResult.Unusable(endpoint.host, it) } ?: ServerSetupResult.Ready
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            ServerSetupResult.SaveFailed
        }
    }

    companion object {
        /** Translated by the test, as only that tells whether a server takes an API key. Any language's word does. */
        const val SAMPLE_TEXT = "Hello"
    }
}
