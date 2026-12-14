package app.katari.text.recognition.provider.openmodels.paddle

import java.text.Bidi

/**
 * Turns a right-to-left line the recognizer read from left to right, in the order it is displayed, back into reading
 * order. The bidirectional algorithm finds the same runs in the displayed order as in the reading order, so laying the
 * runs out again undoes the display: right-to-left words read backwards, while numbers and Latin words, which are
 * displayed left to right inside the line, keep their order.
 */
internal fun rightToLeftReadingOrder(displayed: String): String {
    val bidi = Bidi(displayed, Bidi.DIRECTION_RIGHT_TO_LEFT)
    val levels = ByteArray(bidi.runCount) { bidi.getRunLevel(it).toByte() }
    val runs = Array(bidi.runCount) { run ->
        val text = displayed.substring(bidi.getRunStart(run), bidi.getRunLimit(run))
        if (levels[run] % 2 == 1) text.reversed() else text
    }
    Bidi.reorderVisually(levels, 0, runs, 0, runs.size)
    return runs.joinToString("")
}
