package app.katari.tts.runtime.feature

import app.katari.core.platform.audio.AudioFocusHold
import app.katari.language.api.identification.TextLanguageDetector
import app.katari.language.api.tag.LanguageTag
import app.katari.language.runtime.identification.AutomaticTextLanguageResolution
import app.katari.language.runtime.identification.AutomaticTextLanguageResolver
import app.katari.tts.api.TtsFeature
import app.katari.tts.api.engine.KnownTtsEngine
import app.katari.tts.api.engine.TtsEngineId
import app.katari.tts.api.engine.TtsEngineSelection
import app.katari.tts.api.playback.TtsPlaybackFailureReason
import app.katari.tts.api.playback.TtsPlaybackStart
import app.katari.tts.api.preparation.TtsEngineChoiceReason
import app.katari.tts.api.preparation.TtsLanguageChoiceReason
import app.katari.tts.api.preparation.TtsPreparation
import app.katari.tts.api.preparation.TtsRejectionReason
import app.katari.tts.api.preparation.TtsSystemSetupReason
import app.katari.tts.api.preparation.TtsUnavailableReason
import app.katari.tts.api.preparation.TtsVoiceChoiceReason
import app.katari.tts.api.provider.TtsInputLimit
import app.katari.tts.api.provider.TtsParameterSupport
import app.katari.tts.api.provider.TtsVoiceProcessing
import app.katari.tts.api.request.ResolvedTtsRequest
import app.katari.tts.api.request.TtsLanguageSelection
import app.katari.tts.api.request.TtsParameterSelection
import app.katari.tts.api.request.TtsParameters
import app.katari.tts.api.request.TtsProcessingPolicy
import app.katari.tts.api.request.TtsRequest
import app.katari.tts.api.voice.TtsDefaultVoiceSelection
import app.katari.tts.api.voice.TtsVoice
import app.katari.tts.api.voice.TtsVoiceId
import app.katari.tts.api.voice.TtsVoiceInspection
import app.katari.tts.api.voice.TtsVoiceSelection
import app.katari.tts.runtime.playback.RuntimeReadyTts
import app.katari.tts.runtime.playback.TtsPlaybackCoordinator
import app.katari.tts.runtime.preference.ProfileTtsPreferences
import app.katari.tts.runtime.request.segmentTtsText
import app.katari.tts.spi.engine.KnownTtsEngineCatalog
import app.katari.tts.spi.engine.TtsEngine
import app.katari.tts.spi.engine.TtsEnginePreparation
import app.katari.tts.spi.engine.TtsEngineRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.util.Locale

internal class DefaultTtsFeature(
    private val engineRegistry: TtsEngineRegistry,
    knownEngineCatalog: KnownTtsEngineCatalog,
    private val textLanguageDetectors: List<TextLanguageDetector>,
    private val preferences: ProfileTtsPreferences,
    scope: CoroutineScope,
    audioFocus: AudioFocusHold?,
) : TtsFeature {
    private val owner = Any()
    private val automaticLanguageResolver = AutomaticTextLanguageResolver(textLanguageDetectors)
    private val knownEngines: List<KnownTtsEngine> = knownEngineCatalog.knownEngines
    private val playbackCoordinator = TtsPlaybackCoordinator(
        scope = scope,
        audioFocus = audioFocus,
        mapPreparation = ::mapPreparation,
    )

    override suspend fun prepare(request: TtsRequest): TtsPreparation {
        if (request.text.isBlank()) return TtsPreparation.Rejected(TtsRejectionReason.BlankInput)
        val codePointCount = request.text.codePointCount(0, request.text.length)
        if (codePointCount > MAXIMUM_REQUEST_CODE_POINTS) {
            return TtsPreparation.Rejected(
                TtsRejectionReason.InputTooLarge(codePointCount, MAXIMUM_REQUEST_CODE_POINTS),
            )
        }

        val language = when (val resolution = resolveLanguage(request)) {
            is AutomaticTextLanguageResolution.Resolved -> resolution.language
            is AutomaticTextLanguageResolution.Undetermined -> {
                return TtsPreparation.LanguageChoiceRequired(
                    reason = if (resolution.suggestedLanguages.size > 1) {
                        TtsLanguageChoiceReason.Ambiguous
                    } else {
                        TtsLanguageChoiceReason.Undetermined
                    },
                    suggestedLanguages = resolution.suggestedLanguages,
                )
            }
        }
        val engineId = when (val selection = request.engine) {
            TtsEngineSelection.ProfileDefault -> preferences.selectedEngine()
                ?: return TtsPreparation.EngineChoiceRequired(
                    TtsEngineChoiceReason.NoEngineConfigured,
                    knownEngines,
                )
            is TtsEngineSelection.Explicit -> selection.engine
        }
        val engine = engineRegistry.find(engineId)
            ?: return TtsPreparation.EngineChoiceRequired(
                TtsEngineChoiceReason.SelectedEngineUnavailable(engineId),
                knownEngines,
            )
        val voiceInspection = inspectVoices(engine)
        val availableVoices = when (voiceInspection) {
            is TtsVoiceInspection.Available -> voiceInspection
            is TtsVoiceInspection.VoiceDataRequired -> return TtsPreparation.SystemSetupRequired(
                engine = engineId,
                presentation = engine.presentation,
                reason = TtsSystemSetupReason.VoiceDataRequired,
            )
            is TtsVoiceInspection.Unavailable -> return TtsPreparation.Unavailable(
                TtsUnavailableReason.EngineUnavailable(engineId, voiceInspection.reason),
            )
            is TtsVoiceInspection.Failed -> return TtsPreparation.Unavailable(
                TtsUnavailableReason.ProviderInspectionFailed(engineId, voiceInspection.reason),
            )
        }
        val voices = availableVoices.voices
        val compatibleVoices = voices
            .filter { it.id.engine == engineId && it.supports(language) }
            .sortedWith(VOICE_ORDER)
        val voice = resolveVoice(
            selection = request.voice,
            language = language,
            engine = engine,
            voices = voices,
            engineDefaultVoice = availableVoices.defaultVoice,
        )
            ?: return unavailableVoicePreparation(
                selection = request.voice,
                engine = engineId,
                language = language,
                voices = voices,
                compatibleVoices = compatibleVoices,
            )
        val networkAllowed = when (request.processingPolicy) {
            TtsProcessingPolicy.ProfileDefault -> preferences.allowNetworkVoices.get()
            TtsProcessingPolicy.OnDeviceOnly -> false
            TtsProcessingPolicy.NetworkAllowed -> true
        }
        if (voice.processing == TtsVoiceProcessing.NetworkRequired && !networkAllowed) {
            return TtsPreparation.Unavailable(TtsUnavailableReason.NetworkVoiceProhibited(voice.id))
        }
        val parameters = when (val selection = request.parameters) {
            TtsParameterSelection.ProfileDefault -> TtsParameters(
                speechRate = engine.capabilities.speechRate.nearest(preferences.speechRate.get()),
                pitch = engine.capabilities.pitch.nearest(preferences.pitch.get()),
            )
            is TtsParameterSelection.Explicit -> selection.parameters
        }
        validateParameters(engine, parameters)?.let { return TtsPreparation.Rejected(it) }

        val resolved = ResolvedTtsRequest(
            text = request.text,
            language = language,
            engine = engineId,
            voice = voice,
            parameters = parameters,
            networkProcessingAllowed = networkAllowed,
        )
        val maximumSegmentCodePoints = when (val limit = engine.capabilities.inputLimit) {
            is TtsInputLimit.MaximumCodePoints -> limit.value
            TtsInputLimit.Unspecified -> MAXIMUM_REQUEST_CODE_POINTS
        }
        val segments = segmentTtsText(request.text, maximumSegmentCodePoints)
        val firstRequest = resolved.copy(text = segments.first().text)
        return try {
            when (val preparation = engine.prepare(firstRequest)) {
                is TtsEnginePreparation.Ready -> TtsPreparation.Ready(
                    speech = RuntimeReadyTts(
                        owner = owner,
                        engine = engine,
                        request = resolved,
                        segments = segments,
                        firstProviderRequest = preparation.request,
                    ),
                    request = resolved,
                    presentation = engine.presentation,
                )
                else -> mapPreparation(engine, preparation)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logFailure(engine, "prepare", error)
            TtsPreparation.Unavailable(TtsUnavailableReason.EngineUnavailable(engineId))
        }
    }

    override suspend fun play(ready: app.katari.tts.api.preparation.ReadyTts): TtsPlaybackStart {
        val runtimeReady = ready as? RuntimeReadyTts
            ?: return TtsPlaybackStart.Failed(TtsPlaybackFailureReason.InvalidReadyTts)
        if (runtimeReady.owner !== owner || engineRegistry.find(runtimeReady.request.engine) !== runtimeReady.engine) {
            return TtsPlaybackStart.Failed(TtsPlaybackFailureReason.InvalidReadyTts)
        }
        return try {
            playbackCoordinator.play(runtimeReady)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logFailure(runtimeReady.engine, "play", error)
            TtsPlaybackStart.Failed(TtsPlaybackFailureReason.ProviderFailure(runtimeReady.engine.catalogEntry.id))
        }
    }

    /** Names only the kind of [error], since its message may hold the text to read. */
    private fun logFailure(engine: TtsEngine, step: String, error: Exception) {
        logcat(LogPriority.WARN) { "${engine.catalogEntry.id.value} failed to $step: ${error::class.simpleName}" }
    }

    private suspend fun resolveLanguage(request: TtsRequest): AutomaticTextLanguageResolution {
        return when (val selection = request.language) {
            is TtsLanguageSelection.Explicit -> AutomaticTextLanguageResolution.Resolved(selection.language)
            TtsLanguageSelection.Automatic -> automaticLanguageResolver.resolve(
                text = request.text,
                context = request.languageContext,
            )
        }
    }

    private suspend fun inspectVoices(engine: TtsEngine): TtsVoiceInspection {
        return try {
            engine.inspectVoices()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logcat(LogPriority.WARN, error) { "Couldn't read the voices of ${engine.catalogEntry.id.value}" }
            TtsVoiceInspection.Failed(engine.catalogEntry.id)
        }
    }

    private fun resolveVoice(
        selection: TtsVoiceSelection,
        language: LanguageTag,
        engine: TtsEngine,
        voices: List<TtsVoice>,
        engineDefaultVoice: TtsVoiceId?,
    ): TtsVoice? {
        return when (selection) {
            is TtsVoiceSelection.Explicit -> voices.singleOrNull { it.id == selection.voice }
                ?.takeIf { it.supports(language) && it.id.engine == engine.catalogEntry.id }
            TtsVoiceSelection.LanguageDefault -> {
                val languageOverride = preferences.voice(language).get()
                if (languageOverride != null) {
                    return voices.singleOrNull { it.id == languageOverride }
                        ?.takeIf { it.supports(language) && it.id.engine == engine.catalogEntry.id }
                }

                val profileDefault = when (val configured = preferences.selectedDefaultVoice()) {
                    TtsDefaultVoiceSelection.EngineDefault -> null
                    is TtsDefaultVoiceSelection.Explicit -> voices.singleOrNull { it.id == configured.voice }
                        ?: return null
                }
                profileDefault
                    ?.takeIf { it.supports(language) && it.id.engine == engine.catalogEntry.id }
                    ?: voices.compatibleDefault(
                        language = language,
                        engine = engine.catalogEntry.id,
                        engineDefaultVoice = engineDefaultVoice,
                    )
            }
        }
    }

    private fun List<TtsVoice>.compatibleDefault(
        language: LanguageTag,
        engine: TtsEngineId,
        engineDefaultVoice: TtsVoiceId?,
    ): TtsVoice? {
        val compatible = filter { voice ->
            voice.id.engine == engine && voice.supports(language)
        }
        val local = compatible.filter { it.processing != TtsVoiceProcessing.NetworkRequired }
        return local.singleOrNull { it.id == engineDefaultVoice }
            ?: local.sortedWith(VOICE_ORDER).firstOrNull()
            ?: compatible.sortedWith(VOICE_ORDER).firstOrNull()
    }

    private fun unavailableVoicePreparation(
        selection: TtsVoiceSelection,
        engine: TtsEngineId,
        language: LanguageTag,
        voices: List<TtsVoice>,
        compatibleVoices: List<TtsVoice>,
    ): TtsPreparation {
        val unavailableSelection = when (selection) {
            is TtsVoiceSelection.Explicit -> selection.voice
            TtsVoiceSelection.LanguageDefault -> preferences.voice(language).get()
                ?: (preferences.selectedDefaultVoice() as? TtsDefaultVoiceSelection.Explicit)
                    ?.voice
                    ?.takeIf { selected -> voices.none { it.id == selected } }
        }
        if (unavailableSelection == null && compatibleVoices.isEmpty()) {
            return TtsPreparation.Unavailable(TtsUnavailableReason.UnsupportedLanguage(language))
        }
        return TtsPreparation.VoiceChoiceRequired(
            engine = engine,
            language = language,
            reason = unavailableSelection?.let(TtsVoiceChoiceReason::SelectedVoiceUnavailable)
                ?: TtsVoiceChoiceReason.NoCompatibleVoice,
            voices = compatibleVoices,
        )
    }

    private fun validateParameters(engine: TtsEngine, parameters: TtsParameters): TtsRejectionReason? {
        val rateSupported = engine.capabilities.speechRate.supports(parameters.speechRate)
        if (!rateSupported) return TtsRejectionReason.UnsupportedSpeechRate(parameters.speechRate)
        val pitchSupported = engine.capabilities.pitch.supports(parameters.pitch)
        if (!pitchSupported) return TtsRejectionReason.UnsupportedPitch(parameters.pitch)
        return null
    }

    private fun mapPreparation(ready: RuntimeReadyTts, preparation: TtsEnginePreparation): TtsPreparation {
        return mapPreparation(ready.engine, preparation)
    }

    private fun mapPreparation(
        engine: TtsEngine,
        preparation: TtsEnginePreparation,
    ): TtsPreparation {
        return when (preparation) {
            is TtsEnginePreparation.Ready -> error("Ready TTS preparation must be handled by its caller")
            is TtsEnginePreparation.ProviderDisclosureRequired -> TtsPreparation.ProviderDisclosureRequired(
                engine = engine.catalogEntry.id,
                presentation = engine.presentation,
                disclosure = preparation.disclosure,
            )
            is TtsEnginePreparation.SystemSetupRequired -> TtsPreparation.SystemSetupRequired(
                engine = engine.catalogEntry.id,
                presentation = engine.presentation,
                reason = preparation.reason,
            )
            is TtsEnginePreparation.Unavailable -> TtsPreparation.Unavailable(preparation.reason)
        }
    }

    private fun TtsVoice.supports(language: LanguageTag): Boolean {
        if (this.language == language) return true
        return Locale.forLanguageTag(this.language.value).language == Locale.forLanguageTag(language.value).language
    }

    private fun TtsParameterSupport.supports(value: Float): Boolean {
        return when (this) {
            TtsParameterSupport.Unsupported -> value == 1f
            is TtsParameterSupport.Supported -> value in range.minimum..range.maximum
        }
    }

    private companion object {
        const val MAXIMUM_REQUEST_CODE_POINTS = 50_000
        val VOICE_ORDER = compareBy<TtsVoice>(
            { it.processing == TtsVoiceProcessing.NetworkRequired },
            { it.name.lowercase(Locale.ROOT) },
            { it.id.value },
        )
    }
}
