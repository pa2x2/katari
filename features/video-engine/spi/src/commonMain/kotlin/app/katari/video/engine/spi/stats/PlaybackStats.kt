package app.katari.video.engine.spi.stats

/**
 * The technical figures of what a player plays at one moment, beside what its state already says. A figure the player
 * doesn't know, or doesn't know yet, is null.
 */
data class PlaybackStats(
    /** The engine and its version, such as "mpv 0.42.0". */
    val engine: String,
    /** How the stream is packed, by the format's own name, such as "HLS" or "MP4". */
    val container: String?,
    val picture: PictureStats?,
    val decoder: DecoderStats?,
    val sound: SoundStats?,
    /** What the picture takes now, in bits per second, or what its stream declares where the player doesn't measure it. */
    val pictureBitrate: Long?,
    /** How fast the stream's server delivers, in bits per second; null for a file on the device. */
    val connectionBitrate: Long?,
)

/** The picture as the stream holds it. [mimeType] uses Media3's names. */
data class PictureStats(
    val width: Int,
    val height: Int,
    val frameRate: Double?,
    val mimeType: String?,
    /** The codec's own name for its profile, such as "High" or "Main 10". */
    val profile: String?,
    /** Bits per colour channel. */
    val bitDepth: Int?,
    /** Null for a standard-range picture too. */
    val hdr: HdrFormat?,
)

enum class HdrFormat { Hdr10, Hlg }

/** [hardware] is null where the system doesn't say which a decoder is. [name] is the decoder's own. */
data class DecoderStats(val name: String, val hardware: Boolean?)

/** [mimeType] uses Media3's names. */
data class SoundStats(val mimeType: String?, val sampleRate: Int?, val channelCount: Int?)
