package app.katari.translation.spi.setup

import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.host.TranslationSetupDestination
import app.katari.translation.api.model.TranslationModelId
import app.katari.translation.api.model.TranslationModelOperationResult
import app.katari.translation.api.provider.TranslationProviderDisclosure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

interface TranslationEngineSetup {
    val engine: TranslationEngineId
    val supportsSetup: Boolean
        get() = false

    /** Emits each time the setup found that the engine works; never where the setup is outside the app. */
    val completions: Flow<Unit>
        get() = emptyFlow()

    suspend fun acknowledge(disclosure: TranslationProviderDisclosure)

    suspend fun openSetup(): TranslationSetupResult

    suspend fun downloadModels(
        models: Set<TranslationModelId>,
        allowMeteredNetwork: Boolean,
    ): TranslationModelOperationResult
}

interface TranslationEngineSetupRegistry {
    fun findSetup(engine: TranslationEngineId): TranslationEngineSetup?
}

sealed interface TranslationSetupResult {
    data class Opened(
        val destination: TranslationSetupDestination,
    ) : TranslationSetupResult

    data object Unsupported : TranslationSetupResult

    data object ServiceMissing : TranslationSetupResult

    data object SettingsUnavailable : TranslationSetupResult

    data class Failed(
        val reason: String,
    ) : TranslationSetupResult {
        init {
            require(reason.isNotBlank())
        }
    }
}
