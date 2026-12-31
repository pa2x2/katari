package eu.kanade.tachiyomi.ui.video.player.volume

import android.media.AudioManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.katari.video.engine.spi.player.VideoPlayer
import kotlin.math.roundToInt

/**
 * The player's volume on Android: up to [maxLevel] the music stream's volume. A player that can boost adds
 * [boostLevels] above that, half the device range again, up to the boost's maximum. The boost only holds at full device
 * volume, so turning the device volume down drops it, and it starts off each time the player opens.
 */
internal class DeviceStreamVolume(
    private val audioManager: AudioManager,
) : VideoPlayerVolume {
    override var level by mutableStateOf(0)
        private set
    override var maxLevel by mutableStateOf(1)
        private set
    override var boostLevels by mutableStateOf(0)
        private set

    /** The boost the gesture set, as a level from 0 to [boostLevels]. */
    private var boostLevel = 0

    /** Whether Android showed its refusal since the last [sync], as a swipe goes on asking with every move. */
    private var refusalShown = false

    override val boostPercent: Int
        get() = boostPercentFor(boostLevel)

    val isFull: Boolean
        get() = level >= maxLevel

    /**
     * Whether the volume buttons are for this volume: during a call they are for the call's, and an output whose volume
     * is fixed has none to set.
     */
    val setByButtons: Boolean
        get() = audioManager.mode == AudioManager.MODE_NORMAL && !audioManager.isVolumeFixed

    /**
     * The levels one press of a volume button moves the boost by. Some devices count their volume in far finer levels
     * than a press moves it by, and so the boost's.
     */
    private val boostStep: Int
        get() = (boostLevels / BOOST_PRESSES).coerceAtLeast(1)

    override fun sync(player: VideoPlayer?) {
        refusalShown = false
        read(player)
    }

    private fun read(player: VideoPlayer?) {
        this.maxLevel = audioManager.safeMusicStreamMaxVolume()
        val deviceLevel = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, this.maxLevel)
        val boosts = player?.capabilities?.volumeBoost == true
        boostLevels = if (boosts) (this.maxLevel + 1) / 2 else 0
        if (deviceLevel < this.maxLevel) boostLevel = 0
        boostLevel = boostLevel.coerceAtMost(boostLevels)
        player?.setVolumeBoost(boostPercent)
        level = deviceLevel + boostLevel
    }

    override fun adjust(player: VideoPlayer, level: Int): Int {
        setLevel(player, level)
        return this.level
    }

    private fun setLevel(player: VideoPlayer, level: Int) {
        val wanted = level.coerceIn(0, gestureMaxLevel)
        val deviceLevel = wanted.coerceAtMost(maxLevel)
        boostLevel = wanted - deviceLevel
        if (deviceLevel > this.level) {
            val _ = raiseStream(player) { flags -> setStreamVolume(AudioManager.STREAM_MUSIC, deviceLevel, flags) }
        } else {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, deviceLevel, 0)
            read(player)
        }
    }

    /**
     * Raises the volume by one press of a button, past full only when it [boosts]. False when Android refused, and its
     * own bar shows.
     */
    fun raise(player: VideoPlayer, boosts: Boolean): Boolean {
        if (isFull) {
            if (boosts) setLevel(player, level + boostStep)
            return true
        }
        return raiseStream(player) { flags ->
            adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, flags)
        }
    }

    /**
     * Raises the device's volume through [change], which gets the flags to do it with. False when Android refused, as
     * it does past the volume it warns about on headphones; its own bar and that warning then show.
     */
    private fun raiseStream(player: VideoPlayer, change: AudioManager.(flags: Int) -> Unit): Boolean {
        val before = level
        audioManager.change(0)
        read(player)
        if (level > before) return true
        if (!refusalShown) {
            refusalShown = true
            // The warning shows only for a change that asks for the bar
            audioManager.change(AudioManager.FLAG_SHOW_UI)
            read(player)
        }
        return false
    }

    /** Lowers the volume by one press of a button, the boost before the device's. */
    fun lower(player: VideoPlayer) {
        if (level > maxLevel) {
            setLevel(player, (level - boostStep).coerceAtLeast(maxLevel))
        } else {
            adjustStream(player, AudioManager.ADJUST_LOWER)
        }
    }

    fun toggleMute(player: VideoPlayer) = adjustStream(player, AudioManager.ADJUST_TOGGLE_MUTE)

    /** Leaves the size of the step to Android, which knows how many of the device's levels a press moves. */
    private fun adjustStream(player: VideoPlayer, direction: Int) {
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0)
        read(player)
    }

    private fun boostPercentFor(boostLevel: Int): Int {
        if (boostLevels <= 0) return VideoPlayer.NO_VOLUME_BOOST_PERCENT
        val range = VideoPlayer.MAX_VOLUME_BOOST_PERCENT - VideoPlayer.NO_VOLUME_BOOST_PERCENT
        return VideoPlayer.NO_VOLUME_BOOST_PERCENT + (range * boostLevel / boostLevels.toFloat()).roundToInt()
    }
}

/** About how many presses of a volume button cross the whole boost. */
private const val BOOST_PRESSES = 10

private fun AudioManager.safeMusicStreamMaxVolume(): Int =
    getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
