package eu.kanade.tachiyomi.ui.video.player.stats

/** A codec's name by the MIME type its tracks have, such as "H.264"; one not known here keeps the type's own. */
internal fun codecName(mimeType: String): String =
    CODEC_NAMES[mimeType] ?: mimeType.substringAfter('/').removePrefix("x-").uppercase()

/**
 * The speaker layout sound of [channelCount] channels has unless its stream says otherwise, such as "5.1"; mono and
 * stereo go by their names. Null for a count without a usual layout.
 */
internal fun surroundLayoutName(channelCount: Int): String? = SURROUND_LAYOUT_NAMES[channelCount]

// By Media3's names, which every engine reports
private val CODEC_NAMES = mapOf(
    "video/avc" to "H.264",
    "video/hevc" to "HEVC",
    "video/av01" to "AV1",
    "video/x-vnd.on2.vp8" to "VP8",
    "video/x-vnd.on2.vp9" to "VP9",
    "video/mp4v-es" to "MPEG-4",
    "video/mpeg2" to "MPEG-2",
    "video/dolby-vision" to "Dolby Vision",
    "audio/mp4a-latm" to "AAC",
    "audio/mpeg" to "MP3",
    "audio/opus" to "Opus",
    "audio/vorbis" to "Vorbis",
    "audio/flac" to "FLAC",
    "audio/ac3" to "AC-3",
    "audio/eac3" to "E-AC-3",
    "audio/eac3-joc" to "E-AC-3 Atmos",
    "audio/vnd.dts" to "DTS",
    "audio/vnd.dts.hd" to "DTS-HD",
    "audio/true-hd" to "TrueHD",
)

private val SURROUND_LAYOUT_NAMES = mapOf(3 to "2.1", 4 to "4.0", 5 to "5.0", 6 to "5.1", 7 to "6.1", 8 to "7.1")
