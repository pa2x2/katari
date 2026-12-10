package eu.kanade.tachiyomi.ui.video.player.timing

import kotlin.math.abs
import kotlin.math.roundToLong

/** How far a step of the timing bar or a timing key moves subtitles or sound. */
internal const val TIMING_STEP_MS = 100L

private const val MINUS_SIGN = '−'

/** [delayMs] on the steps' grid and within [timing]'s limit, as every way of setting a timing leaves it. */
internal fun steppedTiming(delayMs: Long, timing: VideoPlayerTiming): Long =
    ((delayMs.toDouble() / TIMING_STEP_MS).roundToLong() * TIMING_STEP_MS)
        .coerceIn(-timing.limitMs, timing.limitMs)

/** [delayMs] in seconds with its sign, as the timing bar shows it: "+0.4", "−1.5", "0.0". */
internal fun signedTimingSeconds(delayMs: Long): String = when {
    delayMs > 0 -> "+${unsignedSeconds(delayMs)}"
    delayMs < 0 -> "$MINUS_SIGN${unsignedSeconds(delayMs)}"
    else -> unsignedSeconds(delayMs)
}

/** [delayMs] in seconds as the dialog's field starts with it, in the signs a keyboard types: "0.4", "-1.5". */
internal fun typedTimingSeconds(delayMs: Long): String =
    if (delayMs < 0) "-${unsignedSeconds(delayMs)}" else unsignedSeconds(delayMs)

/** The [timing] typed as [text], in seconds, with either minus sign for earlier; null when it isn't a number. */
internal fun parseTimingSeconds(text: String, timing: VideoPlayerTiming): Long? {
    val normalized = text.trim().replace(MINUS_SIGN, '-').replace(',', '.').removePrefix("+")
    val seconds = normalized.toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
    return steppedTiming((seconds * 1000).roundToLong(), timing)
}

private fun unsignedSeconds(delayMs: Long): String {
    val tenths = abs((delayMs.toDouble() / TIMING_STEP_MS).roundToLong())
    return "${tenths / 10}.${tenths % 10}"
}
