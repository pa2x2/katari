package app.katari.translation.provider.server.call

import app.katari.core.common.network.isOnThisDevice
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.translation.api.engine.TranslationEngineProblem
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.network.localnetwork.localNetworkAccessDenial
import okhttp3.HttpUrl

/** What a failed call to a translation server says about the server, its key or the network the device is on. */
class ServerProblems(private val hasNetwork: () -> Boolean) {
    @Inject
    constructor(network: NetworkConnectivity) : this({ network.current().hasNetwork })

    /** The call went to the server at [endpoint] with [apiKey]. */
    fun of(error: Exception, endpoint: HttpUrl?, apiKey: String?): TranslationEngineProblem {
        if (error.localNetworkAccessDenial() != null) return TranslationEngineProblem.LocalNetworkDenied
        val failure = (error as? ServerCallException)?.failure ?: return TranslationEngineProblem.Failed
        return when (failure) {
            ServerCallFailure.Connection -> if (endpoint?.isOnThisDevice == true || hasNetwork()) {
                TranslationEngineProblem.Unreachable
            } else {
                TranslationEngineProblem.NoNetwork
            }
            ServerCallFailure.TimedOut -> TranslationEngineProblem.TimedOut
            ServerCallFailure.InvalidAnswer -> TranslationEngineProblem.WrongServer
            is ServerCallFailure.Status -> when {
                failure.aboutApiKey || failure.code in UNAUTHORIZED_STATUSES -> if (apiKey == null) {
                    TranslationEngineProblem.ApiKeyMissing
                } else {
                    TranslationEngineProblem.ApiKeyRefused
                }
                failure.code == DEEPL_QUOTA_EXCEEDED_STATUS -> TranslationEngineProblem.QuotaUsedUp
                failure.code in NOT_SERVED_STATUSES -> TranslationEngineProblem.WrongServer
                else -> TranslationEngineProblem.Failed
            }
        }
    }

    private companion object {
        val UNAUTHORIZED_STATUSES = setOf(401, 403)

        /** No standard status, so no other server means something else by it. */
        const val DEEPL_QUOTA_EXCEEDED_STATUS = 456

        /** A server of the engine's kind has everything Katari asks for: "not found", "method not allowed". */
        val NOT_SERVED_STATUSES = setOf(404, 405)
    }
}
