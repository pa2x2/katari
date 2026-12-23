package app.katari.translation.api.host

import app.katari.language.api.tag.LanguageTag
import app.katari.translation.api.availability.TranslationDeviceAvailability
import app.katari.translation.api.engine.KnownTranslationEngine
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.engine.TranslationEngineInspection
import app.katari.translation.api.language.TranslationDefaultTarget
import app.katari.translation.api.language.TranslationLanguageSupportInspection
import app.katari.translation.api.model.TranslationModelDescriptor
import app.katari.translation.api.provider.TranslationProviderDisclosure
import app.katari.translation.api.request.TranslationTargetLanguageSelection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import tachiyomi.core.common.preference.Preference

/**
 * Provider-neutral host boundary shared by settings and reader surfaces.
 *
 * Provider adapters and setup registries remain internal to `translation:runtime`.
 */
interface TranslationHostActions {
    /**
     * The engines the build carries. Empty where the platform doesn't translate, which hides the translation settings.
     */
    val knownEngines: List<KnownTranslationEngine>

    /**
     * Raw profile preference. [Preference.isSet] distinguishes an explicit choice from the implicit device default.
     */
    val selectedEngine: Preference<TranslationEngineId>
    val defaultTargetLanguage: Preference<TranslationTargetLanguageSelection>

    /**
     * Recently used translation languages, most recently used first.
     *
     * Hosts record explicit user selections with [recordRecentLanguage] so pickers can surface them as one-tap
     * candidates.
     */
    val recentLanguages: Preference<List<LanguageTag>>

    /** Moves [language] to the front of [recentLanguages] after the user explicitly chose it. */
    fun recordRecentLanguage(language: LanguageTag)

    /**
     * The target language requests use when they do not choose one, resolved the same way translation does.
     *
     * Returns null when the profile has no target and the app language has no usable language tag.
     */
    fun defaultTarget(): TranslationDefaultTarget?

    suspend fun deviceAvailability(): TranslationDeviceAvailability

    suspend fun inspectEngines(): TranslationEngineInspection

    /**
     * Emits inspection progress beginning with the engines that are still being checked.
     *
     * Hosts with independently inspectable providers should override this to publish each provider result as it
     * arrives. The default preserves compatibility with hosts that only support an aggregate inspection.
     */
    fun inspectEngineStates(): Flow<TranslationEngineInspection> = flow {
        emit(inspectEngines())
    }

    suspend fun inspectLanguageSupport(
        engine: TranslationEngineId,
    ): TranslationLanguageSupportInspection

    suspend fun acknowledgeProviderDisclosure(
        engine: TranslationEngineId,
        disclosure: TranslationProviderDisclosure,
    ): TranslationHostActionResult

    suspend fun downloadModels(
        engine: TranslationEngineId,
        models: List<TranslationModelDescriptor>,
        allowMeteredNetwork: Boolean = false,
    ): TranslationHostActionResult

    fun supportsSetup(engine: TranslationEngineId): Boolean

    suspend fun openSetup(engine: TranslationEngineId): TranslationHostActionResult

    /** Emits each time the setup [openSetup] opens finds that [engine] works, for work that waits for it. */
    fun setupCompletions(engine: TranslationEngineId): Flow<Unit>

    /** Whether translating with [engine] sends text over the network, which background translation waits for. */
    fun usesNetwork(engine: TranslationEngineId): Boolean

    fun setSelectedEngine(engine: TranslationEngineId)

    fun setDefaultTargetLanguage(language: LanguageTag?)
}

sealed interface TranslationHostActionResult {
    data object Completed : TranslationHostActionResult

    data object ModelsReady : TranslationHostActionResult

    data class ModelsFailed(
        val reason: String,
    ) : TranslationHostActionResult {
        init {
            require(reason.isNotBlank())
        }
    }

    data class SetupOpened(
        val destination: TranslationSetupDestination,
    ) : TranslationHostActionResult

    data object SetupUnsupported : TranslationHostActionResult

    data object ServiceMissing : TranslationHostActionResult

    data object SettingsUnavailable : TranslationHostActionResult

    data class Failed(
        val reason: String,
    ) : TranslationHostActionResult {
        init {
            require(reason.isNotBlank())
        }
    }
}

enum class TranslationSetupDestination {
    InApp,
    External,
}
