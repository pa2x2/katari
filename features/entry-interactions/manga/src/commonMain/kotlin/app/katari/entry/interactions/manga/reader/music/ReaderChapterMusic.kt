package app.katari.entry.interactions.manga.reader.music

import app.katari.core.platform.audio.AudioFocusChange
import app.katari.core.platform.audio.AudioFocusHold
import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings
import app.katari.entry.viewer.settings.updateEntry
import app.katari.video.engine.spi.VideoEngine
import app.katari.video.engine.spi.VideoPlayerRole
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Plays the music a chapter's pages play under: the track of the page the viewer says decides it (the top one of a
 * strip, the first read of those a pager shows), starting on its own, fading over into the next track, repeating
 * while its pages are shown, and going on where it stopped when its pages are back, within the open chapter.
 *
 * It costs reading nothing while no page has music: the viewers report a page only when another one takes its place,
 * and that is a comparison here. Players exist only while a track plays or fades, and fades are the only timed work.
 *
 * Everything runs on the main thread, as the players need; only fetching or unpacking a track goes to the IO pool.
 */
internal class ReaderChapterMusic(
    private val engine: VideoEngine,
    /** Null where every app is heard at once. */
    private val focus: AudioFocusHold?,
    settings: Flow<MangaReaderSettingsBindings>,
    speaking: Flow<Boolean>,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow(ReaderMusicState())
    val state: StateFlow<ReaderMusicState> = mutableState.asStateFlow()

    private var bindings: MangaReaderSettingsBindings? = null
    private var shown: ReaderPage? = null
    private var shownChapterId: Long? = null
    private var active = false
    private var enabled = false
    private var volume = 0

    /** Since the sound was lost for good, until the music is turned on again. */
    private var stopped = false
    private var speaking = false
    private var held = false

    /** A loss for a moment hasn't been followed by the sound coming back. */
    private var lostForNow = false
    private var quieter = false
    private var paused = false

    /** The track asked for, whether it plays yet or is still fetched; null for silence. */
    private var target: MusicTrack? = null
    private var current: Voice? = null
    private var starting: Job? = null
    private val voices = mutableListOf<Voice>()
    private val positions = HashMap<MusicTrack, Long>()

    init {
        settings
            .onEach { bindings = it }
            .flatMapLatest { it.chapterMusic.state }
            .map { it.effectiveValue }
            .distinctUntilChanged()
            .onEach { value ->
                enabled = value
                publishState()
                update()
            }
            .launchIn(scope)
        settings
            .flatMapLatest { it.musicVolume.state }
            .map { it.effectiveValue }
            .distinctUntilChanged()
            .onEach { value ->
                volume = value
                voices.forEach(::applyGain)
            }
            .launchIn(scope)
        speaking
            .distinctUntilChanged()
            .onEach(::onSpeaking)
            .launchIn(scope)
    }

    /** [page] now decides the track, or nothing does, as when a pager shows a chapter transition. */
    fun show(page: ReaderPage?) {
        if (page === shown) return
        shown = page
        val chapterId = page?.chapter?.chapter?.id
        if (chapterId != shownChapterId) {
            shownChapterId = chapterId
            // A track goes on where it stopped only within the open chapter
            positions.keys.retainAll { it.chapterId == chapterId }
            publishState()
        }
        update()
    }

    /** Whether the reader is on screen; the music stops while it isn't. */
    fun setActive(active: Boolean) {
        if (this.active == active) return
        this.active = active
        update()
    }

    /** The music button: plays again after the sound was lost, or turns the series' music off or on. */
    fun toggle() {
        if (enabled && stopped) {
            stopped = false
            publishState()
            update()
            return
        }
        val binding = bindings?.chapterMusic ?: return
        scope.launchIO { binding.updateEntry(!enabled) }
    }

    fun close() = silence()

    /** Stops every track at once, keeping where each got to, and gives the sound back. */
    private fun silence() {
        starting?.cancel()
        starting = null
        voices.forEach { voice ->
            voice.fade?.cancel()
            keepPosition(voice)
            voice.player.release()
        }
        voices.clear()
        current = null
        target = null
        releaseFocus()
    }

    private fun publishState() {
        val chapter = shown?.chapter
        mutableState.update {
            ReaderMusicState(
                offered = chapter?.pages?.any { page -> page.musicKey != null } == true,
                on = enabled && !stopped,
            )
        }
    }

    private fun update() {
        val page = shown
        val chapterId = shownChapterId
        val wanted = if (active && enabled && !stopped && page != null && chapterId != null) {
            page.musicKey?.let { MusicTrack(chapterId, it) }
        } else {
            null
        }
        if (wanted == target) return
        target = wanted
        starting?.cancel()
        starting = null
        current?.let(::fadeOut)
        current = null
        if (wanted == null || page == null) {
            releaseFocusIfSilent()
            return
        }
        val fading = voices.firstOrNull { it.track == wanted }
        if (fading != null) {
            current = fading
            fadeTo(fading, 1f)
            return
        }
        starting = scope.launch { start(wanted, page) }
    }

    private suspend fun start(track: MusicTrack, page: ReaderPage) {
        val uri = try {
            withIOContext { page.chapter.pageLoader?.musicUri(page) }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            logcat(LogPriority.WARN, error) { "Chapter music track ${track.key} failed to load" }
            null
        }
        if (uri == null || !takeFocus()) {
            // Tried again once another page asks for it
            target = null
            starting = null
            releaseFocusIfSilent()
            return
        }
        val player = engine.createPlayer(VideoStream(VideoRequest(uri)), VideoPlayerRole.Music)
        val voice = Voice(track, player)
        voices += voice
        current = voice
        applyGain(voice)
        player.setRepeatOne(true)
        player.prepare()
        positions[track]?.let(player::seekTo)
        if (paused) player.setPlayWhenReady(false) else player.play()
        fadeTo(voice, 1f)
    }

    private fun fadeOut(voice: Voice) {
        fadeTo(voice, 0f) {
            keepPosition(voice)
            voice.player.release()
            voices -= voice
            releaseFocusIfSilent()
        }
    }

    /** Keeps where [voice] got to for its pages' return, unless it fades out of a chapter that was left meanwhile. */
    private fun keepPosition(voice: Voice) {
        if (voice.track.chapterId == shownChapterId) positions[voice.track] = voice.player.currentPositionMs
    }

    private fun fadeTo(voice: Voice, level: Float, then: () -> Unit = {}) {
        voice.fade?.cancel()
        voice.fade = scope.launch {
            val from = voice.level
            val steps = (abs(level - from) * FADE_STEPS).roundToInt()
            for (step in 1..steps) {
                delay(FADE_MS / FADE_STEPS)
                voice.level = from + (level - from) * step / steps
                applyGain(voice)
            }
            voice.level = level
            applyGain(voice)
            then()
        }
    }

    private fun applyGain(voice: Voice) {
        val lowered = if (speaking || quieter) LOWERED_LEVEL else 1f
        voice.player.setVolume(voice.level * volume / MAX_VOLUME * lowered)
    }

    private fun takeFocus(): Boolean {
        if (held) return true
        // The reader's own read-aloud holds the sound now, and taking it would stop the speech; it's taken once the
        // speech ends
        if (speaking) return true
        held = focus?.take(::onFocusChange) ?: true
        return held
    }

    private fun releaseFocusIfSilent() {
        if (voices.isEmpty() && current == null && starting?.isActive != true) releaseFocus()
    }

    private fun releaseFocus() {
        if (held) focus?.release()
        held = false
        lostForNow = false
        quieter = false
        applyPause()
    }

    private fun onFocusChange(change: AudioFocusChange) {
        when (change) {
            AudioFocusChange.Lost -> {
                // Another app's sound starts, or the headphones came out: the music stops at once, as players do
                stopped = true
                silence()
                publishState()
                return
            }
            AudioFocusChange.LostForNow -> lostForNow = true
            AudioFocusChange.Quieter -> quieter = true
            AudioFocusChange.Regained -> {
                lostForNow = false
                quieter = false
            }
        }
        applyPause()
        voices.forEach(::applyGain)
    }

    private fun onSpeaking(speaking: Boolean) {
        this.speaking = speaking
        if (!speaking && !held && voices.isNotEmpty()) {
            held = focus?.take(::onFocusChange) ?: true
            if (!held) onFocusChange(AudioFocusChange.Lost)
        }
        applyPause()
        voices.forEach(::applyGain)
    }

    /**
     * Pauses for a moment's loss of the sound, unless the reader's read-aloud took it, which the music plays under,
     * lowered, instead.
     */
    private fun applyPause() {
        val pause = lostForNow && !speaking
        if (pause == paused) return
        paused = pause
        voices.forEach { if (pause) it.player.pause() else it.player.play() }
    }

    private class Voice(val track: MusicTrack, val player: VideoPlayer) {
        /** How far it has faded in, from 0 (silent) to 1. */
        var level = 0f
        var fade: Job? = null
    }

    private data class MusicTrack(val chapterId: Long, val key: String)

    private companion object {
        const val FADE_MS = 1_000L
        const val FADE_STEPS = 20
        const val MAX_VOLUME = 100f

        // About 13 dB down on the players' volume scale, as far as the system lowers sound for a notification
        const val LOWERED_LEVEL = 0.6f
    }
}

/** [offered]: the chapter on screen has music. [on]: it plays, as the series' setting and the sound allow. */
internal data class ReaderMusicState(
    val offered: Boolean = false,
    val on: Boolean = false,
)
