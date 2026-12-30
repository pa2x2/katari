package app.katari.tts.runtime.host

import app.katari.language.api.tag.LanguageTag
import app.katari.tts.api.availability.TtsDeviceAvailability
import app.katari.tts.api.engine.KnownTtsEngine
import app.katari.tts.api.engine.TtsEngineAction
import app.katari.tts.api.engine.TtsEngineBuildAvailability
import app.katari.tts.api.engine.TtsEngineId
import app.katari.tts.api.engine.TtsEngineInspection
import app.katari.tts.api.engine.TtsEngineState
import app.katari.tts.api.engine.TtsEngineStatus
import app.katari.tts.api.host.TtsHostActionResult
import app.katari.tts.api.host.TtsHostActions
import app.katari.tts.api.provider.TtsProviderDisclosure
import app.katari.tts.api.voice.TtsDefaultVoiceSelection
import app.katari.tts.api.voice.TtsVoiceId
import app.katari.tts.api.voice.TtsVoiceInspection
import app.katari.tts.runtime.preference.ProfileTtsPreferences
import app.katari.tts.spi.engine.KnownTtsEngineCatalog
import app.katari.tts.spi.engine.TtsEngine
import app.katari.tts.spi.engine.TtsEngineDeviceAvailability
import app.katari.tts.spi.engine.TtsEngineRegistry
import app.katari.tts.spi.setup.TtsEngineSetup
import app.katari.tts.spi.setup.TtsEngineSetupRegistry
import app.katari.tts.spi.setup.TtsSetupResult
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.util.system.logcat

internal class DefaultTtsHostActions(
    override val isOffered: Boolean,
    private val preferences: ProfileTtsPreferences,
    private val engineRegistry: TtsEngineRegistry,
    catalog: KnownTtsEngineCatalog,
    private val setupRegistry: TtsEngineSetupRegistry,
) : TtsHostActions {
    override val knownEngines: List<KnownTtsEngine> = catalog.knownEngines
    override val selectedEngine: Preference<TtsEngineId> = preferences.engine
    override val speechRate: Preference<Float> = preferences.speechRate
    override val pitch: Preference<Float> = preferences.pitch
    override val allowNetworkVoices: Preference<Boolean> = preferences.allowNetworkVoices

    override suspend fun deviceAvailability(): TtsDeviceAvailability {
        if (knownEngines.isEmpty()) return TtsDeviceAvailability.NoEnginesInstalled
        val selected = preferences.selectedEngine() ?: return TtsDeviceAvailability.EngineNotConfigured
        val engine = engineRegistry.find(selected)
            ?: return if (knownEngines.any { it.id == selected }) {
                TtsDeviceAvailability.SelectedEngineUnavailable(selected)
            } else {
                TtsDeviceAvailability.SelectedEngineMissing(selected)
            }
        return inspectDevice(engine).toApi(selected)
    }

    override suspend fun inspectEngines(): TtsEngineInspection {
        val resolvedEngine = preferences.selectedEngine()
        val states = knownEngines.map { known ->
            val engine = engineRegistry.find(known.id)
            val buildAvailability = known.buildAvailability
            val status = when {
                buildAvailability is TtsEngineBuildAvailability.NotIncluded ->
                    TtsEngineStatus.Unavailable(buildAvailability.reason)
                engine == null -> TtsEngineStatus.NotInstalled()
                else -> inspectDevice(engine).toStatus()
            }
            TtsEngineState(
                engine = known,
                presentation = engine?.presentation,
                status = status,
                action = status.action()?.takeIf { supportsSetup(known.id) },
                capabilities = engine?.capabilities,
            )
        }
        return TtsEngineInspection(
            engines = states,
            selectedEngine = resolvedEngine,
            selectionResolved = true,
        )
    }

    override suspend fun inspectVoices(engine: TtsEngineId): TtsVoiceInspection {
        val installed = engineRegistry.find(engine)
            ?: return TtsVoiceInspection.Unavailable(engine)
        return try {
            installed.refreshVoices()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logcat(LogPriority.WARN, error) { "Couldn't read the voices of ${engine.value}" }
            TtsVoiceInspection.Failed(engine)
        }
    }

    override suspend fun acknowledgeProviderDisclosure(
        engine: TtsEngineId,
        disclosure: TtsProviderDisclosure,
    ): TtsHostActionResult = performSetup(engine) {
        acknowledge(disclosure)
        TtsHostActionResult.Completed
    }

    override fun supportsSetup(engine: TtsEngineId): Boolean {
        return setupRegistry.findSetup(engine)?.supportsSetup == true
    }

    override suspend fun openSetup(engine: TtsEngineId): TtsHostActionResult = performSetup(engine) {
        openSetup().toApi()
    }

    override suspend fun installVoiceData(
        engine: TtsEngineId,
        languages: Set<LanguageTag>,
    ): TtsHostActionResult = performSetup(engine) {
        if (languages.isEmpty()) {
            TtsHostActionResult.Failed
        } else {
            installVoiceData(languages).toApi()
        }
    }

    override fun selectedVoice(language: LanguageTag): TtsVoiceId? = preferences.voice(language).get()

    override fun selectedDefaultVoice(): TtsDefaultVoiceSelection = preferences.selectedDefaultVoice()

    override fun selectedVoiceOverrides(): Map<LanguageTag, TtsVoiceId> = preferences.voiceOverrides()

    override fun setSelectedEngine(engine: TtsEngineId) {
        selectedEngine.set(engine)
    }

    override fun setSelectedVoice(language: LanguageTag, voice: TtsVoiceId?) {
        preferences.setVoice(language, voice)
    }

    override fun setSelectedDefaultVoice(voice: TtsDefaultVoiceSelection) {
        preferences.setDefaultVoice(voice)
    }

    private suspend fun inspectDevice(engine: TtsEngine): TtsEngineDeviceAvailability {
        return try {
            engine.inspectDevice()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logcat(LogPriority.WARN, error) { "Couldn't check ${engine.catalogEntry.id.value}" }
            TtsEngineDeviceAvailability.Failed()
        }
    }

    private suspend fun performSetup(
        engine: TtsEngineId,
        action: suspend TtsEngineSetup.() -> TtsHostActionResult,
    ): TtsHostActionResult {
        val setup = setupRegistry.findSetup(engine) ?: return TtsHostActionResult.SetupUnsupported
        return try {
            setup.action()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logcat(LogPriority.WARN, error) { "Couldn't set up ${engine.value}" }
            TtsHostActionResult.Failed
        }
    }

    private fun TtsEngineDeviceAvailability.toApi(engine: TtsEngineId): TtsDeviceAvailability {
        return when (this) {
            TtsEngineDeviceAvailability.Available -> TtsDeviceAvailability.Available
            is TtsEngineDeviceAvailability.NotInstalled -> TtsDeviceAvailability.SelectedEngineMissing(engine)
            is TtsEngineDeviceAvailability.ConfigurationRequired ->
                TtsDeviceAvailability.SelectedEngineUnavailable(engine, reason)
            TtsEngineDeviceAvailability.ServiceMissing -> TtsDeviceAvailability.SelectedEngineUnavailable(engine)
            is TtsEngineDeviceAvailability.VoiceDataRequired ->
                TtsDeviceAvailability.SelectedEngineUnavailable(engine, reason)
            is TtsEngineDeviceAvailability.Unavailable -> TtsDeviceAvailability.SelectedEngineUnavailable(
                engine,
                reason,
            )
            is TtsEngineDeviceAvailability.Failed -> TtsDeviceAvailability.ProviderFailure(engine, reason)
        }
    }

    private fun TtsEngineDeviceAvailability.toStatus(): TtsEngineStatus {
        return when (this) {
            TtsEngineDeviceAvailability.Available -> TtsEngineStatus.Ready
            is TtsEngineDeviceAvailability.NotInstalled -> TtsEngineStatus.NotInstalled(reason)
            is TtsEngineDeviceAvailability.ConfigurationRequired -> TtsEngineStatus.ConfigurationRequired(reason)
            TtsEngineDeviceAvailability.ServiceMissing -> TtsEngineStatus.Unavailable()
            is TtsEngineDeviceAvailability.VoiceDataRequired -> TtsEngineStatus.VoiceDataRequired(reason)
            is TtsEngineDeviceAvailability.Unavailable -> TtsEngineStatus.Unavailable(reason)
            is TtsEngineDeviceAvailability.Failed -> TtsEngineStatus.Failed(reason)
        }
    }

    private fun TtsEngineStatus.action(): TtsEngineAction? {
        return when (this) {
            is TtsEngineStatus.NotInstalled -> TtsEngineAction.Install
            is TtsEngineStatus.ConfigurationRequired -> TtsEngineAction.Configure
            is TtsEngineStatus.VoiceDataRequired -> TtsEngineAction.SetupVoiceData
            else -> null
        }
    }

    private fun TtsSetupResult.toApi(): TtsHostActionResult {
        return when (this) {
            TtsSetupResult.Completed -> TtsHostActionResult.Completed
            is TtsSetupResult.Opened -> TtsHostActionResult.SetupOpened(destination)
            TtsSetupResult.Unsupported -> TtsHostActionResult.SetupUnsupported
            TtsSetupResult.ServiceMissing -> TtsHostActionResult.ServiceMissing
            TtsSetupResult.SettingsUnavailable -> TtsHostActionResult.SettingsUnavailable
            TtsSetupResult.Failed -> TtsHostActionResult.Failed
        }
    }
}
