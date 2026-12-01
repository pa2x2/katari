package app.katari.gradle.mascot

/**
 * Turns an even-odd outline into one a non-zero fill cuts the same way, by running every outline after the first
 * against it: a hole drawn in the same direction as its border would otherwise fill in. Enough for Pon's arm clip, a
 * frame with one hole in it, written with absolute lines and curves.
 */
internal object PonPathOutline {
    private val COMMAND = Regex("""([MLHVCZ])([^MLHVCZ]*)""")
    private val NUMBER = Regex("""-?\d*\.?\d+(?:[eE][-+]?\d+)?""")

    fun nonZeroFromEvenOdd(pathData: String): String {
        check(pathData.none { it.isLetter() && it !in "MLHVCZe" }) { "clip $pathData uses commands this can't turn" }
        val outlines = outlines(pathData)
        val direction = outlines.first().signedArea() > 0
        return outlines.mapIndexed { index, outline ->
            if (index > 0 && outline.signedArea() > 0 == direction) outline.reversed() else outline
        }.joinToString(" ") { it.pathData() }
    }

    private class Point(val x: Float, val y: Float)

    /** A line when [control1] and [control2] are null, a cubic curve otherwise. */
    private class Segment(val start: Point, val control1: Point?, val control2: Point?, val end: Point)

    private class Outline(val segments: List<Segment>) {
        fun signedArea(): Float = segments.sumOf {
            (it.start.x * it.end.y - it.end.x * it.start.y).toDouble()
        }.toFloat()

        fun reversed() = Outline(segments.reversed().map { Segment(it.end, it.control2, it.control1, it.start) })

        fun pathData(): String = buildString {
            val start = segments.first().start
            append("M${start.x} ${start.y}")
            segments.forEach { segment ->
                if (segment.control1 == null || segment.control2 == null) {
                    append(" L${segment.end.x} ${segment.end.y}")
                } else {
                    append(" C${segment.control1.x} ${segment.control1.y} ${segment.control2.x} ${segment.control2.y}")
                    append(" ${segment.end.x} ${segment.end.y}")
                }
            }
            append(" Z")
        }
    }

    private fun outlines(pathData: String): List<Outline> {
        val outlines = mutableListOf<Outline>()
        var segments = mutableListOf<Segment>()
        var start = Point(0f, 0f)
        var current = start
        fun close() {
            if (current.x != start.x || current.y != start.y) segments += Segment(current, null, null, start)
            if (segments.isNotEmpty()) outlines += Outline(segments)
            segments = mutableListOf()
            current = start
        }
        COMMAND.findAll(pathData.trim()).forEach { match ->
            val numbers = NUMBER.findAll(match.groupValues[2]).map { it.value.toFloat() }.toList()
            when (match.groupValues[1]) {
                "M" -> {
                    if (segments.isNotEmpty()) close()
                    start = Point(numbers[0], numbers[1])
                    current = start
                }
                "L" -> numbers.chunked(2).forEach { (x, y) ->
                    segments += Segment(current, null, null, Point(x, y)).also { current = it.end }
                }
                "H" -> numbers.forEach { x ->
                    segments +=
                        Segment(current, null, null, Point(x, current.y)).also { current = it.end }
                }
                "V" -> numbers.forEach { y ->
                    segments +=
                        Segment(current, null, null, Point(current.x, y)).also { current = it.end }
                }
                "C" -> numbers.chunked(6).forEach { (x1, y1, x2, y2, x, y) ->
                    segments += Segment(current, Point(x1, y1), Point(x2, y2), Point(x, y)).also { current = it.end }
                }
                "Z" -> close()
            }
        }
        if (segments.isNotEmpty()) close()
        return outlines
    }

    private operator fun <T> List<T>.component6(): T = this[5]
}
