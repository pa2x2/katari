package app.katari.gradle.extensioncompatibility

/**
 * Consecutive versions of one library, or a single one: whole numbers when [major] is null, else minor versions of
 * [major]. A range never crosses major versions, since nothing says which minor version was a major version's last.
 *
 * A single version whose library isn't released yet is marked: with the candidate the app was built against (`18-rc1`),
 * or as `1.7 (pre-release)` when that has no name of its own. The mark is only for people to read, since extensions
 * don't always say which candidate they were built with.
 */
internal class VersionRange private constructor(
    private val major: Int?,
    private val numbers: IntRange,
    private val preReleaseMark: String?,
) {
    /** Without marks, as the loader compares them. */
    val versions: List<String> get() = numbers.map(::version)

    val isUnnamedPreRelease: Boolean get() = preReleaseMark == UNNAMED_PRE_RELEASE

    /** The numbers and the candidate's name. It lacks the unnamed mark, which is a word the app has to translate. */
    val untranslatedText: String
        get() {
            val ends = listOf(numbers.first, numbers.last).distinct().joinToString("–", transform = ::version)
            return if (preReleaseMark == null || isUnnamedPreRelease) ends else ends + preReleaseMark
        }

    fun isContinuedBy(next: VersionRange): Boolean =
        preReleaseMark == null &&
            next.preReleaseMark == null &&
            major == next.major &&
            numbers.last + 1 == next.numbers.first

    /** As the file writes it. */
    override fun toString(): String =
        if (isUnnamedPreRelease) untranslatedText + UNNAMED_PRE_RELEASE else untranslatedText

    private fun version(number: Int): String = if (major == null) "$number" else "$major.$number"

    companion object {
        private const val UNNAMED_PRE_RELEASE = " (pre-release)"
        private val VERSION = Regex("(?:(\\d+)\\.)?(\\d+)")
        private val PRE_RELEASE = Regex("(.+?)(-[a-z]+\\d+|${Regex.escape(UNNAMED_PRE_RELEASE)})")

        /** Null for anything but a version, marked or not, or an ascending range of one major version's. */
        fun parse(text: String): VersionRange? {
            val (numbers, mark) = PRE_RELEASE.matchEntire(text)?.destructured?.let { (numbers, mark) ->
                numbers to mark
            }
                ?: (text to null)
            val ends = numbers.split('–').map { VERSION.matchEntire(it)?.destructured ?: return null }
            if (ends.size > 2 || (ends.size == 2 && mark != null)) return null
            val (firstMajor, first) = ends.first()
            val (lastMajor, last) = ends.last()
            if (firstMajor != lastMajor || (ends.size == 2 && first.toInt() >= last.toInt())) return null
            return VersionRange(firstMajor.toIntOrNull(), first.toInt()..last.toInt(), mark)
        }
    }
}
