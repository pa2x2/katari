package app.katari.tts.runtime.playback

import app.katari.core.platform.audio.AudioFocusChange
import app.katari.core.platform.audio.AudioFocusHold
import app.katari.tts.api.playback.TtsPlaybackFailureReason
import app.katari.tts.api.playback.TtsPlaybackSession
import app.katari.tts.api.playback.TtsPlaybackStart
import app.katari.tts.api.playback.TtsPlaybackState
import app.katari.tts.api.playback.TtsStopReason
import app.katari.tts.api.playback.TtsStopResult
import app.katari.tts.api.playback.TtsTextRange
import app.katari.tts.api.preparation.TtsPreparation
import app.katari.tts.spi.engine.TtsEngine
import app.katari.tts.spi.engine.TtsEngineExecution
import app.katari.tts.spi.engine.TtsEnginePlayback
import app.katari.tts.spi.engine.TtsEnginePlaybackEvent
import app.katari.tts.spi.engine.TtsEnginePreparation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.util.concurrent.atomic.AtomicBoolean

internal class TtsPlaybackCoordinator(
    private val scope: CoroutineScope,
    /** Null where every app is heard at once. */
    private val audioFocus: AudioFocusHold?,
    private val mapPreparation: (RuntimeReadyTts, TtsEnginePreparation) -> TtsPreparation,
) {
    private val mutex = Mutex()
    private var current: RuntimeTtsPlaybackSession? = null
    private var retainedEngine: TtsEngine? = null

    suspend fun play(ready: RuntimeReadyTts): TtsPlaybackStart = mutex.withLock {
        val revalidated = ready.engine.revalidate(ready.firstProviderRequest)
        if (revalidated !is TtsEnginePreparation.Ready) {
            return@withLock TtsPlaybackStart.PreparationChanged(mapPreparation(ready, revalidated))
        }

        val replacedSession = current
        val replaceResult = replacedSession?.stopInternal(TtsStopReason.Replaced)
        current = null
        audioFocus?.release()
        if (replaceResult is TtsStopResult.Failed) {
            return@withLock TtsPlaybackStart.Failed(
                TtsPlaybackFailureReason.ProviderFailure(
                    engine = replacedSession.engine,
                    message = replaceResult.reason,
                ),
            )
        }
        if (retainedEngine !== ready.engine) {
            retainedEngine?.let { engine -> release(engine) }
            retainedEngine = null
        }
        if (audioFocus?.take(::onAudioFocusChange) == false) {
            return@withLock TtsPlaybackStart.Failed(TtsPlaybackFailureReason.AudioFocusUnavailable)
        }

        when (val execution = ready.engine.play(revalidated.request)) {
            is TtsEngineExecution.Started -> {
                val session = RuntimeTtsPlaybackSession(
                    ready = ready,
                    firstPlayback = execution.playback,
                    scope = scope,
                    stop = ::stop,
                    finished = ::finished,
                )
                current = session
                retainedEngine = ready.engine
                session.start()
                TtsPlaybackStart.Started(session)
            }

            is TtsEngineExecution.PreparationChanged -> {
                audioFocus?.release()
                TtsPlaybackStart.PreparationChanged(mapPreparation(ready, execution.preparation))
            }

            is TtsEngineExecution.Failed -> {
                audioFocus?.release()
                TtsPlaybackStart.Failed(
                    TtsPlaybackFailureReason.ProviderFailure(
                        engine = ready.engine.catalogEntry.id,
                        message = execution.message,
                    ),
                )
            }
        }
    }

    private fun onAudioFocusChange(change: AudioFocusChange) {
        // Speech stops for any other sound, as half a sentence lost under it can't be made up for
        if (change == AudioFocusChange.Regained) return
        scope.launch {
            mutex.withLock {
                val _ = current?.stopInternal(TtsStopReason.AudioFocusLost)
                current = null
                audioFocus?.release()
            }
        }
    }

    private suspend fun stop(session: RuntimeTtsPlaybackSession): TtsStopResult = mutex.withLock {
        if (current !== session) {
            return@withLock if (session.isTerminal) TtsStopResult.AlreadyTerminal else TtsStopResult.Superseded
        }
        try {
            session.stopInternal(TtsStopReason.Requested)
        } finally {
            current = null
            audioFocus?.release()
        }
    }

    private fun finished(session: RuntimeTtsPlaybackSession) {
        scope.launch {
            mutex.withLock {
                if (current === session) {
                    current = null
                    audioFocus?.release()
                }
            }
        }
    }

    private suspend fun release(engine: TtsEngine) {
        try {
            engine.release()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // A failed cleanup must not prevent a different engine from starting.
        }
    }
}

private class RuntimeTtsPlaybackSession(
    private val ready: RuntimeReadyTts,
    private val firstPlayback: TtsEnginePlayback,
    private val scope: CoroutineScope,
    private val stop: suspend (RuntimeTtsPlaybackSession) -> TtsStopResult,
    private val finished: (RuntimeTtsPlaybackSession) -> Unit,
) : TtsPlaybackSession {
    private val mutableState = MutableStateFlow<TtsPlaybackState>(TtsPlaybackState.Starting)
    private val terminal = AtomicBoolean()
    private var playback: TtsEnginePlayback? = firstPlayback
    private var playbackJob: Job? = null

    override val state: StateFlow<TtsPlaybackState> = mutableState
    val engine = ready.engine.catalogEntry.id
    val isTerminal: Boolean
        get() = terminal.get()

    fun start() {
        playbackJob = scope.launch {
            try {
                playSegments()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                fail("TTS playback failed unexpectedly")
            }
        }
    }

    override suspend fun stop(): TtsStopResult = stop(this)

    suspend fun stopInternal(reason: TtsStopReason): TtsStopResult {
        if (!terminal.compareAndSet(false, true)) return TtsStopResult.AlreadyTerminal
        val providerResult = try {
            withContext(NonCancellable) { playback?.stop() }
        } catch (error: Exception) {
            logcat(LogPriority.WARN, error) { "${ready.engine.catalogEntry.id.value} couldn't stop speaking" }
            app.katari.tts.spi.engine.TtsEngineStopResult.Failed()
        }
        playbackJob?.cancel()
        return when (providerResult) {
            null,
            app.katari.tts.spi.engine.TtsEngineStopResult.Stopped,
            app.katari.tts.spi.engine.TtsEngineStopResult.AlreadyTerminal,
            -> {
                mutableState.value = TtsPlaybackState.Stopped(reason)
                TtsStopResult.Stopped
            }

            is app.katari.tts.spi.engine.TtsEngineStopResult.Failed -> {
                mutableState.value = TtsPlaybackState.Failed(
                    TtsPlaybackFailureReason.ProviderFailure(ready.engine.catalogEntry.id, providerResult.message),
                )
                TtsStopResult.Failed(providerResult.message)
            }
        }
    }

    private suspend fun playSegments() {
        var currentPlayback = firstPlayback
        ready.segments.forEachIndexed { index, segment ->
            if (index > 0) {
                val segmentRequest = ready.request.copy(text = segment.text)
                val preparation = ready.engine.prepare(segmentRequest)
                val providerReady = preparation as? TtsEnginePreparation.Ready
                    ?: return fail(message = null)
                val revalidated = ready.engine.revalidate(providerReady.request)
                val currentReady = revalidated as? TtsEnginePreparation.Ready
                    ?: return fail(message = null)
                currentPlayback = when (val execution = ready.engine.play(currentReady.request)) {
                    is TtsEngineExecution.Started -> execution.playback
                    is TtsEngineExecution.PreparationChanged ->
                        return fail(message = null)
                    is TtsEngineExecution.Failed -> return fail(execution.message)
                }
                playback = currentPlayback
            }

            val terminalEvent = currentPlayback.events.first { event ->
                when (event) {
                    TtsEnginePlaybackEvent.Started -> mutableState.value = TtsPlaybackState.Speaking()
                    is TtsEnginePlaybackEvent.RangeStarted -> {
                        mutableState.value = TtsPlaybackState.Speaking(
                            TtsTextRange(
                                startInclusive = segment.startOffset + event.range.startInclusive,
                                endExclusive = segment.startOffset + event.range.endExclusive,
                            ),
                        )
                    }
                    TtsEnginePlaybackEvent.Completed,
                    TtsEnginePlaybackEvent.Stopped,
                    is TtsEnginePlaybackEvent.Failed,
                    -> Unit
                }
                event is TtsEnginePlaybackEvent.Completed ||
                    event is TtsEnginePlaybackEvent.Stopped ||
                    event is TtsEnginePlaybackEvent.Failed
            }
            when (terminalEvent) {
                TtsEnginePlaybackEvent.Completed -> Unit
                TtsEnginePlaybackEvent.Stopped -> return stoppedByProvider()
                is TtsEnginePlaybackEvent.Failed -> return fail(terminalEvent.message)
                else -> error("Non-terminal TTS event escaped terminal selection")
            }
        }
        if (terminal.compareAndSet(false, true)) {
            mutableState.value = TtsPlaybackState.Completed
            finished(this)
        }
    }

    private fun stoppedByProvider() {
        if (terminal.compareAndSet(false, true)) {
            mutableState.value = TtsPlaybackState.Stopped(TtsStopReason.Requested)
            finished(this)
        }
    }

    private fun fail(message: String?) {
        if (terminal.compareAndSet(false, true)) {
            mutableState.value = TtsPlaybackState.Failed(
                TtsPlaybackFailureReason.ProviderFailure(
                    engine = ready.engine.catalogEntry.id,
                    message = message,
                ),
            )
            finished(this)
        }
    }
}
