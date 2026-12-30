package app.katari.tts.provider.android.connection

import android.app.Application
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import app.katari.tts.api.request.ResolvedTtsRequest
import app.katari.tts.spi.engine.TtsEngineExecution
import app.katari.tts.spi.engine.TtsEngineStopResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

internal class AndroidTtsConnection(
    private val application: Application,
    private val enginePackage: String,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val blockingDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val initializationMutex = Mutex()
    private val voiceSnapshotMutex = Mutex()
    private val playbacks = ConcurrentHashMap<String, AndroidTtsPlayback>()
    private val utteranceIds = AtomicLong()

    @Volatile
    private var instance: TextToSpeech? = null

    @Volatile
    private var voiceSnapshot: AndroidTtsVoiceSnapshot? = null

    suspend fun voiceSnapshot(forceRefresh: Boolean = false): AndroidTtsVoiceSnapshot {
        if (!forceRefresh) voiceSnapshot?.let { return it }
        return voiceSnapshotMutex.withLock {
            if (!forceRefresh) voiceSnapshot?.let { return@withLock it }
            voiceSnapshot = null
            withInstance { textToSpeech ->
                AndroidTtsVoiceSnapshot(
                    voices = textToSpeech.voices.orEmpty(),
                    defaultVoice = textToSpeech.defaultVoice,
                )
            }.also { voiceSnapshot = it }
        }
    }

    suspend fun resolveVoice(name: String): Voice? = voiceSnapshot().find(name)

    suspend fun play(request: ResolvedTtsRequest, voice: Voice): TtsEngineExecution = withInstance { tts ->
        if (request.text.length > TextToSpeech.getMaxSpeechInputLength()) {
            return@withInstance refused("the text is longer than it takes")
        }
        if (voice.name != request.voice.id.value) {
            return@withInstance refused("the voice isn't the requested one")
        }
        if (tts.setVoice(voice) != TextToSpeech.SUCCESS ||
            tts.setSpeechRate(request.parameters.speechRate) != TextToSpeech.SUCCESS ||
            tts.setPitch(request.parameters.pitch) != TextToSpeech.SUCCESS ||
            tts.setAudioAttributes(SPEECH_AUDIO_ATTRIBUTES) != TextToSpeech.SUCCESS
        ) {
            return@withInstance refused("it rejected the voice, speed or pitch")
        }

        val utteranceId = "$enginePackage:${utteranceIds.incrementAndGet()}"
        val playback = AndroidTtsPlayback(utteranceId, ::stop)
        playbacks[utteranceId] = playback
        val result = tts.speak(
            request.text,
            TextToSpeech.QUEUE_FLUSH,
            Bundle.EMPTY,
            utteranceId,
        )
        if (result != TextToSpeech.SUCCESS) {
            playbacks.remove(utteranceId)
            playback.failed()
            refused("it rejected the text")
        } else {
            TtsEngineExecution.Started(playback)
        }
    }

    suspend fun shutdown() {
        initializationMutex.withLock {
            val activeInstance = instance
            instance = null
            voiceSnapshot = null
            withContext(blockingDispatcher) {
                activeInstance?.shutdown()
                playbacks.values.forEach(AndroidTtsPlayback::stopped)
                playbacks.clear()
            }
        }
    }

    private suspend fun stop(playback: AndroidTtsPlayback): TtsEngineStopResult {
        if (playbacks[playback.utteranceId] !== playback) return TtsEngineStopResult.AlreadyTerminal
        return try {
            val result = withContext(blockingDispatcher) { instance?.stop() ?: TextToSpeech.ERROR }
            playbacks.remove(playback.utteranceId)
            if (result == TextToSpeech.SUCCESS) {
                playback.stopped()
                TtsEngineStopResult.Stopped
            } else {
                TtsEngineStopResult.Failed()
            }
        } catch (error: RuntimeException) {
            logcat(LogPriority.WARN, error) { "$enginePackage couldn't stop speaking" }
            TtsEngineStopResult.Failed()
        }
    }

    /** [reason] is for developers, so it only goes to the log. */
    private fun refused(reason: String): TtsEngineExecution {
        logcat(LogPriority.WARN) { "$enginePackage can't speak: $reason" }
        return TtsEngineExecution.Failed()
    }

    private suspend fun <T> withInstance(action: (TextToSpeech) -> T): T {
        val initialized = initializedInstance()
        return withContext(blockingDispatcher) { action(initialized) }
    }

    private suspend fun initializedInstance(): TextToSpeech {
        instance?.let { return it }
        return initializationMutex.withLock {
            instance?.let { return@withLock it }
            val initialized = withTimeout(INITIALIZATION_TIMEOUT_MILLIS) {
                withContext(mainDispatcher) {
                    val status = CompletableDeferred<Int>()
                    val textToSpeech = TextToSpeech(
                        application,
                        { result -> status.complete(result) },
                        enginePackage,
                    )
                    var ready = false
                    try {
                        val result = status.await()
                        if (result != TextToSpeech.SUCCESS) {
                            throw AndroidTtsConnectionException("Android TTS initialization failed")
                        }
                        textToSpeech.setOnUtteranceProgressListener(ProgressListener())
                        ready = true
                        textToSpeech
                    } finally {
                        if (!ready) textToSpeech.shutdown()
                    }
                }
            }
            instance = initialized
            initialized
        }
    }

    private inner class ProgressListener : UtteranceProgressListener() {
        override fun onStart(utteranceId: String) {
            playbacks[utteranceId]?.started()
        }

        override fun onDone(utteranceId: String) {
            playbacks.remove(utteranceId)?.completed()
        }

        @Deprecated("Required by the Android callback contract")
        override fun onError(utteranceId: String) {
            playbacks.remove(utteranceId)?.failed()
        }

        override fun onError(utteranceId: String, errorCode: Int) {
            logcat(LogPriority.WARN) { "$enginePackage stopped speaking with error $errorCode" }
            playbacks.remove(utteranceId)?.failed()
        }

        override fun onStop(utteranceId: String, interrupted: Boolean) {
            playbacks.remove(utteranceId)?.stopped()
        }

        override fun onRangeStart(utteranceId: String, start: Int, end: Int, frame: Int) {
            playbacks[utteranceId]?.rangeStarted(start, end)
        }
    }

    private companion object {
        const val INITIALIZATION_TIMEOUT_MILLIS = 10_000L
        val SPEECH_AUDIO_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }
}

internal class AndroidTtsConnectionException(message: String) : RuntimeException(message)
