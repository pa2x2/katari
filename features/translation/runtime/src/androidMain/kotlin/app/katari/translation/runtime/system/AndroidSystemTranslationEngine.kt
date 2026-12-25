package app.katari.translation.runtime.system

import app.katari.language.api.tag.LanguageTag
import app.katari.language.api.tag.closestAmong
import app.katari.translation.api.engine.KnownTranslationEngine
import app.katari.translation.api.engine.PlatformTranslationEngine
import app.katari.translation.api.engine.TranslationEngineArtwork
import app.katari.translation.api.engine.TranslationEngineBuildAvailability
import app.katari.translation.api.engine.TranslationEngineDetails
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.engine.TranslationEngineProblem
import app.katari.translation.api.engine.TranslationProviderId
import app.katari.translation.api.host.TranslationSetupDestination
import app.katari.translation.api.language.TranslationLanguageSupportInspection
import app.katari.translation.api.model.TranslationModelId
import app.katari.translation.api.model.TranslationModelOperationResult
import app.katari.translation.api.preparation.TranslationSystemSetupReason
import app.katari.translation.api.preparation.TranslationUnavailableReason
import app.katari.translation.api.provider.TranslationInvocationPolicy
import app.katari.translation.api.provider.TranslationProviderDisclosure
import app.katari.translation.api.provider.TranslationProviderPresentation
import app.katari.translation.api.request.ResolvedTranslationRoute
import app.katari.translation.runtime.R
import app.katari.translation.spi.engine.ReadyTranslationEngineRequest
import app.katari.translation.spi.engine.TranslationEngine
import app.katari.translation.spi.engine.TranslationEngineDeviceAvailability
import app.katari.translation.spi.engine.TranslationEngineExecution
import app.katari.translation.spi.engine.TranslationEnginePreparation
import app.katari.translation.spi.setup.TranslationEngineSetup
import app.katari.translation.spi.setup.TranslationSetupResult
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

internal class AndroidSystemTranslationEngine(
    private val platform: AndroidSystemTranslationPlatform,
) : TranslationEngine, TranslationEngineSetup {
    override val catalogEntry = KnownTranslationEngine(
        id = ENGINE_ID,
        providerId = PROVIDER_ID,
        providerName = "Android",
        engineName = PlatformTranslationEngine.AndroidSystem.engineName,
        buildAvailability = TranslationEngineBuildAvailability.Included,
        artwork = TranslationEngineArtwork.Bundled(R.drawable.ic_android_robot),
        details = TranslationEngineDetails(
            description = "Uses Android’s translation service on this device.",
            processingLocation = "Android translation service on this device.",
            privacyDescription = "Katari passes selected text to Android’s translation service. " +
                "Android controls model downloads and whether the configured service uses a network.",
            artworkAttribution = ANDROID_ROBOT_ATTRIBUTION,
            artworkAttributionUrl = ANDROID_BRAND_GUIDELINES_URL,
        ),
        documentationUrl = ANDROID_TRANSLATION_DOCUMENTATION_URL,
    )
    override val presentation = TranslationProviderPresentation(
        providerId = PROVIDER_ID,
        providerName = catalogEntry.providerName,
        engineName = catalogEntry.engineName,
        invocationPolicy = TranslationInvocationPolicy.Immediate,
    )
    override val maximumInputCodePoints: Int? = null
    override val engine: TranslationEngineId = ENGINE_ID
    override val supportsSetup = true

    override suspend fun inspectDevice(): TranslationEngineDeviceAvailability {
        return when (val inspection = platform.inspectDevice()) {
            AndroidSystemDeviceInspection.Available -> TranslationEngineDeviceAvailability.Available
            AndroidSystemDeviceInspection.ServiceMissing -> TranslationEngineDeviceAvailability.ServiceMissing
            is AndroidSystemDeviceInspection.Failed ->
                TranslationEngineDeviceAvailability.Unavailable(failed(inspection.reason))
        }
    }

    override suspend fun inspectLanguageSupport(): TranslationLanguageSupportInspection =
        platform.inspectLanguageSupport()

    override suspend fun prepare(route: ResolvedTranslationRoute): TranslationEnginePreparation {
        val ready = AndroidSystemReadyRequest(
            pair = AndroidSystemTranslationPair(route.sourceLanguage, route.targetLanguage),
        )
        return platform.inspect(ready.pair).toPreparation(ready)
    }

    override suspend fun revalidate(
        ready: ReadyTranslationEngineRequest,
    ): TranslationEnginePreparation {
        val systemReady = ready.requireOwned()
        return platform.inspect(systemReady.pair).toPreparation(systemReady)
    }

    override suspend fun translate(
        ready: ReadyTranslationEngineRequest,
        text: String,
    ): TranslationEngineExecution {
        val systemReady = ready.requireOwned()
        return when (
            val result = platform.translate(
                pair = systemReady.pair,
                text = text,
            )
        ) {
            is AndroidSystemPlatformExecution.Success ->
                TranslationEngineExecution.Success(result.translatedText)
            is AndroidSystemPlatformExecution.CapabilityChanged ->
                TranslationEngineExecution.PreparationChanged(
                    result.inspection.toPreparation(systemReady),
                )
            AndroidSystemPlatformExecution.ContextUnsupported ->
                TranslationEngineExecution.PreparationChanged(
                    TranslationEnginePreparation.Unavailable(
                        TranslationUnavailableReason.UnsupportedLanguagePair(
                            systemReady.pair.source,
                            systemReady.pair.target,
                        ),
                    ),
                )
            AndroidSystemPlatformExecution.TranslatorRefused ->
                TranslationEngineExecution.PreparationChanged(
                    TranslationEnginePreparation.SystemSetupRequired(
                        TranslationSystemSetupReason.ProviderActionRequired(LANGUAGES_REFUSED_DESCRIPTION),
                    ),
                )
            AndroidSystemPlatformExecution.NoTranslation -> TranslationEngineExecution.NoTranslation
            is AndroidSystemPlatformExecution.Failed ->
                TranslationEngineExecution.Failed(failed(result.reason))
        }
    }

    override suspend fun acknowledge(disclosure: TranslationProviderDisclosure) = Unit

    override suspend fun openSetup(): TranslationSetupResult {
        return when (val result = platform.openSettings()) {
            AndroidSystemPlatformSetup.Opened ->
                TranslationSetupResult.Opened(TranslationSetupDestination.External)
            AndroidSystemPlatformSetup.ServiceMissing -> TranslationSetupResult.ServiceMissing
            AndroidSystemPlatformSetup.SettingsUnavailable -> TranslationSetupResult.SettingsUnavailable
            is AndroidSystemPlatformSetup.Failed -> TranslationSetupResult.Failed(result.reason)
        }
    }

    override suspend fun downloadModels(
        models: Set<TranslationModelId>,
        allowMeteredNetwork: Boolean,
    ): TranslationModelOperationResult {
        return TranslationModelOperationResult.Failed(
            "Android system translation models are managed by system settings",
        )
    }

    /** Android's [reason] is for developers, so it only goes to the log. */
    private fun failed(reason: String): TranslationEngineProblem {
        logcat(LogPriority.WARN) { "Android system translation failed: $reason" }
        return TranslationEngineProblem.Failed
    }

    private fun ReadyTranslationEngineRequest.requireOwned(): AndroidSystemReadyRequest {
        require(this is AndroidSystemReadyRequest) {
            "Ready Translation request was not created by the Android system engine"
        }
        return this
    }

    private suspend fun AndroidSystemTranslationInspection.toPreparation(
        ready: AndroidSystemReadyRequest,
    ): TranslationEnginePreparation {
        return when (this) {
            AndroidSystemTranslationInspection.ServiceMissing ->
                TranslationEnginePreparation.Unavailable(TranslationUnavailableReason.ServiceMissing)
            AndroidSystemTranslationInspection.UnsupportedPair ->
                TranslationEnginePreparation.Unavailable(
                    TranslationUnavailableReason.UnsupportedLanguagePair(
                        ready.pair.source,
                        ready.pair.target,
                    ),
                )
            is AndroidSystemTranslationInspection.Failed ->
                TranslationEnginePreparation.Failed(failed(reason))
            is AndroidSystemTranslationInspection.Capability -> when (state) {
                AndroidSystemCapabilityState.OnDevice -> TranslationEnginePreparation.Ready(ready)
                AndroidSystemCapabilityState.AvailableToDownload ->
                    TranslationEnginePreparation.SystemSetupRequired(
                        TranslationSystemSetupReason.LanguageModelsRequired(missingLanguages(ready.pair)),
                    )
                AndroidSystemCapabilityState.Downloading ->
                    TranslationEnginePreparation.SetupInProgress()
                AndroidSystemCapabilityState.Unavailable ->
                    TranslationEnginePreparation.Unavailable(
                        TranslationUnavailableReason.UnsupportedLanguagePair(
                            ready.pair.source,
                            ready.pair.target,
                        ),
                    )
            }
        }
    }

    /**
     * The languages [pair] lacks. Android only tells which pairs it is ready for, but it takes every language by way of
     * English, which it brings along.
     */
    private suspend fun missingLanguages(pair: AndroidSystemTranslationPair): List<LanguageTag> {
        val others = listOf(pair.source, pair.target).filter { it.closestAmong(listOf(ENGLISH)) == null }
        val missing = others.filter { language ->
            val throughEnglish = if (language == pair.source) {
                AndroidSystemTranslationPair(language, ENGLISH)
            } else {
                AndroidSystemTranslationPair(ENGLISH, language)
            }
            val capability = platform.inspect(throughEnglish) as? AndroidSystemTranslationInspection.Capability
            capability?.state != AndroidSystemCapabilityState.OnDevice
        }
        return missing.ifEmpty { others }
    }

    private data class AndroidSystemReadyRequest(
        val pair: AndroidSystemTranslationPair,
    ) : ReadyTranslationEngineRequest

    companion object {
        val ENGINE_ID = PlatformTranslationEngine.AndroidSystem.id
        val PROVIDER_ID = TranslationProviderId("android")
        private val ENGLISH = LanguageTag.require("en")
        private const val LANGUAGES_REFUSED_DESCRIPTION =
            "Android’s translation service didn’t accept these languages. " +
                "Download them again in Android’s translation settings."
        private const val ANDROID_ROBOT_ATTRIBUTION =
            "The Android robot is reproduced or modified from work created and shared by Google and used " +
                "according to terms described in the Creative Commons 3.0 Attribution License."
        private const val ANDROID_BRAND_GUIDELINES_URL =
            "https://developer.android.com/distribute/marketing-tools/brand-guidelines"
        private const val ANDROID_TRANSLATION_DOCUMENTATION_URL =
            "https://developer.android.com/reference/android/view/translation/TranslationManager"
    }
}
