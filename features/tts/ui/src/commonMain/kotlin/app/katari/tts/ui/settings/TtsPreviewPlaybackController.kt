package app.katari.tts.ui.settings

import app.katari.language.api.tag.LanguageTag
import app.katari.tts.api.TtsFeature
import app.katari.tts.api.playback.TtsPlaybackSession
import app.katari.tts.api.playback.TtsPlaybackStart
import app.katari.tts.api.playback.TtsPlaybackState
import app.katari.tts.api.preparation.TtsPreparation
import app.katari.tts.api.request.TtsLanguageSelection
import app.katari.tts.api.request.TtsRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

internal class TtsPreviewPlaybackController(
    private val feature: TtsFeature,
    private val scope: CoroutineScope,
    private val currentState: () -> TtsPreviewState,
    private val updateState: (TtsPreviewState) -> Unit,
) : AutoCloseable {
    private var job: Job? = null
    private var session: TtsPlaybackSession? = null
    private var generation = 0L
    private var closed = false

    fun toggle(language: LanguageTag) {
        toggle(
            TtsRequest(
                text = previewSample(language).text,
                language = TtsLanguageSelection.Explicit(language),
            ),
        )
    }

    fun toggle(request: TtsRequest) {
        if (closed) return
        when (currentState()) {
            TtsPreviewState.Preparing,
            TtsPreviewState.Speaking,
            -> stop()
            else -> start(request)
        }
    }

    fun play(request: TtsRequest) {
        if (closed) return
        start(request)
    }

    fun stop() {
        generation += 1
        job?.cancel()
        job = null
        val activeSession = session
        session = null
        updateState(TtsPreviewState.Idle)
        if (activeSession != null) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                withContext(NonCancellable) { val _ = activeSession.stop() }
            }
        }
    }

    override fun close() {
        if (closed) return
        stop()
        closed = true
    }

    private fun start(request: TtsRequest) {
        stop()
        val activeGeneration = ++generation
        updateState(TtsPreviewState.Preparing)
        job = scope.launch {
            try {
                when (
                    val preparation = feature.prepare(
                        request,
                    )
                ) {
                    is TtsPreparation.Ready -> play(preparation, activeGeneration)
                    else -> update(activeGeneration, TtsPreviewState.ActionRequired(preparation))
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                logcat(LogPriority.WARN, error) { "Couldn't preview a voice" }
                update(activeGeneration, TtsPreviewState.Failed(reason = null))
            }
        }
    }

    private suspend fun play(preparation: TtsPreparation.Ready, activeGeneration: Long) {
        if (activeGeneration != generation || closed) return
        when (val start = feature.play(preparation.speech)) {
            is TtsPlaybackStart.Started -> observe(start.session, activeGeneration)
            is TtsPlaybackStart.PreparationChanged -> update(
                activeGeneration,
                TtsPreviewState.ActionRequired(start.preparation),
            )
            is TtsPlaybackStart.Failed -> update(
                activeGeneration,
                TtsPreviewState.Failed(start.reason),
            )
        }
    }

    private suspend fun observe(activeSession: TtsPlaybackSession, activeGeneration: Long) {
        if (activeGeneration != generation || closed) {
            withContext(NonCancellable) { val _ = activeSession.stop() }
            return
        }
        session = activeSession
        activeSession.state.first { playback ->
            when (playback) {
                TtsPlaybackState.Starting -> {
                    update(activeGeneration, TtsPreviewState.Preparing)
                    false
                }
                is TtsPlaybackState.Speaking -> {
                    update(activeGeneration, TtsPreviewState.Speaking)
                    false
                }
                TtsPlaybackState.Completed,
                is TtsPlaybackState.Stopped,
                -> finish(activeGeneration, TtsPreviewState.Idle)
                is TtsPlaybackState.Failed -> finish(
                    activeGeneration,
                    TtsPreviewState.Failed(playback.reason),
                )
            }
        }
    }

    private fun finish(activeGeneration: Long, state: TtsPreviewState): Boolean {
        if (activeGeneration == generation && !closed) {
            updateState(state)
            session = null
        }
        return true
    }

    private fun update(activeGeneration: Long, state: TtsPreviewState) {
        if (activeGeneration == generation && !closed) {
            updateState(state)
        }
    }
}
