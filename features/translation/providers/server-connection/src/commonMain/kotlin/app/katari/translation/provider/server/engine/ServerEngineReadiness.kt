package app.katari.translation.provider.server.engine

import app.katari.core.common.network.isOnThisDevice
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.engine.TranslationEngineProblem
import app.katari.translation.api.language.TranslationLanguageSupportInspection
import app.katari.translation.api.preparation.TranslationSystemSetupReason
import app.katari.translation.api.preparation.TranslationUnavailableReason
import app.katari.translation.api.provider.TranslationProviderDisclosure
import app.katari.translation.api.request.ResolvedTranslationRoute
import app.katari.translation.provider.server.ServerConnectionSettings
import app.katari.translation.provider.server.call.ServerProblems
import app.katari.translation.spi.engine.ReadyTranslationEngineRequest
import app.katari.translation.spi.engine.TranslationEngineDeviceAvailability
import app.katari.translation.spi.engine.TranslationEnginePreparation
import dev.icerock.moko.resources.StringResource
import kotlinx.coroutines.CancellationException

/**
 * What an engine that translates through a server of the user's own checks before it translates: that a tested
 * connection is configured, that the server answers with its languages, that the user accepted the [disclosure], and
 * that the server translates between the languages asked for.
 *
 * @param service the provider's service for the configured connection, or null while none is configured.
 * @param languages asks [service] for the languages of the server.
 * @param refreshedLanguages the languages the server has now, or null when the ones given are as recent as can be
 * asked for; used when they lack a language, which the server may have gained since.
 */
class ServerEngineReadiness<S : Any, L : ServerLanguages>(
    private val engine: TranslationEngineId,
    private val settings: ServerConnectionSettings,
    private val problems: ServerProblems,
    private val disclosure: TranslationProviderDisclosure,
    private val configurationDescription: StringResource,
    private val service: () -> S?,
    private val languages: suspend (S) -> L,
    private val refreshedLanguages: suspend (S, L) -> L? = { _, _ -> null },
) {
    suspend fun inspectDevice(): TranslationEngineDeviceAvailability {
        val service = verifiedService()
            ?: return TranslationEngineDeviceAvailability.ConfigurationRequired(configurationDescription)
        return try {
            if (languages(service).isEmpty) {
                TranslationEngineDeviceAvailability.ConfigurationRequired(configurationDescription)
            } else {
                TranslationEngineDeviceAvailability.Available
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            TranslationEngineDeviceAvailability.Unavailable(problem(error))
        }
    }

    suspend fun inspectLanguageSupport(): TranslationLanguageSupportInspection {
        val service = verifiedService()
            ?: return TranslationLanguageSupportInspection.Unavailable(configurationDescription)
        return try {
            languages(service).languageSupport()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            TranslationLanguageSupportInspection.Unavailable()
        }
    }

    suspend fun prepare(route: ResolvedTranslationRoute): TranslationEnginePreparation {
        val service = verifiedService() ?: return setupRequired()
        return try {
            val languages = languages(service)
            if (!settings.disclosureAccepted) {
                return TranslationEnginePreparation.ProviderDisclosureRequired(disclosure)
            }
            val codes = languages.codes(route)
                ?: refreshedLanguages(service, languages)?.codes(route)
                ?: return TranslationEnginePreparation.Unavailable(
                    TranslationUnavailableReason.UnsupportedLanguagePair(route.sourceLanguage, route.targetLanguage),
                )
            TranslationEnginePreparation.Ready(ServerReadyRequest(route, codes.source, codes.target))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            TranslationEnginePreparation.Failed(problem(error))
        }
    }

    /** What [ready] was prepared for, which must have been prepared by this engine. */
    fun owned(ready: ReadyTranslationEngineRequest): ServerReadyRequest {
        require(ready is ServerReadyRequest && ready.route.engine == engine) {
            "Ready Translation request was not created by ${engine.value}"
        }
        return ready
    }

    /** What [error], thrown by a call to the server, says is wrong. */
    fun problem(error: Exception): TranslationEngineProblem =
        problems.of(error, settings.endpoint, settings.apiKey)

    val usesNetwork: Boolean
        get() = settings.endpoint?.isOnThisDevice != true

    fun setupRequired() = TranslationEnginePreparation.SystemSetupRequired(
        TranslationSystemSetupReason.ProviderActionRequired(configurationDescription),
    )

    private fun verifiedService(): S? = if (settings.isInitiallyVerified) service() else null
}

/** A [route] the server is ready to translate, with the codes it calls the route's languages by. */
data class ServerReadyRequest(
    val route: ResolvedTranslationRoute,
    val sourceCode: String,
    val targetCode: String,
) : ReadyTranslationEngineRequest
