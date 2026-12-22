package app.katari.gradle.extensioncompatibility

/**
 * Consecutive versions of one library, or a single one: whole numbers when [major] is null, else minor versions of
 * [major]. A range never crosses major versions, since nothing says which minor version was a major version's last.
 */
internal class VersionRange private constructor(
    private val major: Int?,
    private val numbers: IntRange,
) {
    val versions: List<String> get() = numbers.map(::version)

    fun isContinuedBy(next: VersionRange): Boolean = major == next.major && numbers.last + 1 == next.numbers.first

    override fun toString(): String =
        if (numbers.first ==
            numbers.last
        ) {
            version(numbers.first)
        } else {
            "${version(numbers.first)}–${version(numbers.last)}"
        }

    private fun version(number: Int): String = if (major == null) "$number" else "$major.$number"

    companion object {
        private val VERSION = Regex("(?:(\\d+)\\.)?(\\d+)")

        /** Null for anything but a version or an ascending range of one major version's. */
        fun parse(text: String): VersionRange? {
            val ends = text.split('–').map { VERSION.matchEntire(it)?.destructured ?: return null }
            if (ends.size > 2) return null
            val (firstMajor, first) = ends.first()
            val (lastMajor, last) = ends.last()
            if (firstMajor != lastMajor || (ends.size == 2 && first.toInt() >= last.toInt())) return null
            return VersionRange(firstMajor.toIntOrNull(), first.toInt()..last.toInt())
        }
    }
}
