package app.katari.tts.spi.engine

import app.katari.tts.api.engine.KnownTtsEngine
import app.katari.tts.api.engine.TtsEngineId
import app.katari.tts.api.preparation.TtsSystemSetupReason
import app.katari.tts.api.preparation.TtsUnavailableReason
import app.katari.tts.api.provider.TtsProviderCapabilities
import app.katari.tts.api.provider.TtsProviderDisclosure
import app.katari.tts.api.provider.TtsProviderPresentation
import app.katari.tts.api.request.ResolvedTtsRequest
import app.katari.tts.api.voice.TtsVoiceInspection

/** Provider adapter for bounded foreground speech. */
interface TtsEngine {
    val catalogEntry: KnownTtsEngine
    val presentation: TtsProviderPresentation
    val capabilities: TtsProviderCapabilities

    /** Request-independent inspection. Implementations must not send or manufacture user text. */
    suspend fun inspectDevice(): TtsEngineDeviceAvailability

    /** Voice catalog inspection. Implementations must not send or manufacture user text. */
    suspend fun inspectVoices(): TtsVoiceInspection

    /** Refreshes provider-owned voice data before returning the catalog. */
    suspend fun refreshVoices(): TtsVoiceInspection = inspectVoices()

    suspend fun prepare(request: ResolvedTtsRequest): TtsEnginePreparation

    suspend fun revalidate(ready: ReadyTtsEngineRequest): TtsEnginePreparation

    suspend fun play(ready: ReadyTtsEngineRequest): TtsEngineExecution

    /** Releases initialized provider resources when the runtime switches engines. */
    suspend fun release() = Unit
}

sealed interface TtsEngineDeviceAvailability {
    data object Available : TtsEngineDeviceAvailability

    /** [reason] tells the user what to install, when the engine knows. */
    data class NotInstalled(
        val reason: String? = null,
    ) : TtsEngineDeviceAvailability {
        init {
            require(reason == null || reason.isNotBlank())
        }
    }

    data class ConfigurationRequired(
        val reason: String,
    ) : TtsEngineDeviceAvailability {
        init {
            require(reason.isNotBlank())
        }
    }

    data object ServiceMissing : TtsEngineDeviceAvailability

    data class VoiceDataRequired(
        val reason: String? = null,
    ) : TtsEngineDeviceAvailability {
        init {
            require(reason == null || reason.isNotBlank())
        }
    }

    data class Unavailable(
        val reason: String? = null,
    ) : TtsEngineDeviceAvailability {
        init {
            require(reason == null || reason.isNotBlank())
        }
    }

    data class Failed(
        val reason: String? = null,
    ) : TtsEngineDeviceAvailability {
        init {
            require(reason == null || reason.isNotBlank())
        }
    }
}

/** Provider-owned opaque state. Only the engine that produced it may execute it. */
interface ReadyTtsEngineRequest

sealed interface TtsEnginePreparation {
    data class Ready(
        val request: ReadyTtsEngineRequest,
    ) : TtsEnginePreparation

    data class ProviderDisclosureRequired(
        val disclosure: TtsProviderDisclosure,
    ) : TtsEnginePreparation

    data class SystemSetupRequired(
        val reason: TtsSystemSetupReason,
    ) : TtsEnginePreparation

    data class Unavailable(
        val reason: TtsUnavailableReason,
    ) : TtsEnginePreparation
}

interface TtsEngineRegistry {
    val engines: List<TtsEngine>

    fun find(engine: TtsEngineId): TtsEngine?
}

interface KnownTtsEngineCatalog {
    val knownEngines: List<KnownTtsEngine>
}
