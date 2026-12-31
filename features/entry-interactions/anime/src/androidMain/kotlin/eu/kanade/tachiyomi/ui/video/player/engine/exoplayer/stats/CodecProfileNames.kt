package eu.kanade.tachiyomi.ui.video.player.engine.exoplayer.stats

/**
 * The profile a stream's codec string names, in the codec's own words as mpv has them: "High" for avc1.640028,
 * "Main 10" for hvc1.2.4.L120.90. Null for a codec or profile not known here.
 */
internal fun codecProfileName(codecs: String): String? {
    val parts = codecs.substringBefore(',').trim().split('.')
    val profile = parts.getOrNull(1) ?: return null
    return when (parts.first()) {
        "avc1", "avc3" -> AVC_PROFILES[profile.take(AVC_PROFILE_DIGITS).uppercase()]
        "hvc1", "hev1" -> HEVC_PROFILES[profile]
        "av01" -> AV1_PROFILES[profile]
        "vp09" -> profile.toIntOrNull()?.let { "Profile $it" }
        else -> null
    }
}

// profile_idc in hexadecimal
private val AVC_PROFILES = mapOf(
    "42" to "Baseline",
    "4D" to "Main",
    "58" to "Extended",
    "64" to "High",
    "6E" to "High 10",
    "7A" to "High 4:2:2",
    "F4" to "High 4:4:4 Predictive",
)
private const val AVC_PROFILE_DIGITS = 2

// general_profile_idc
private val HEVC_PROFILES = mapOf("1" to "Main", "2" to "Main 10", "4" to "Rext")

private val AV1_PROFILES = mapOf("0" to "Main", "1" to "High", "2" to "Professional")
