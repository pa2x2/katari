package app.katari.gradle.tasks

/** Blanks comments and string literal contents while keeping line breaks, so findings keep their line numbers. */
internal fun String.withoutCommentsAndStrings(): String = blanked(keepStrings = false)

/** Blanks comments alone, for telling whether two files say the same to the compiler. */
internal fun String.withoutComments(): String = blanked(keepStrings = true)

private fun String.blanked(keepStrings: Boolean): String {
    val out = StringBuilder(length)
    var index = 0
    while (index < length) {
        val char = this[index]
        when {
            startsWith("//", index) -> {
                while (index < length && this[index] != '\n') {
                    out.append(' ')
                    index++
                }
            }
            startsWith("/*", index) -> {
                val end = indexOf("*/", index + 2).let { if (it < 0) length else it + 2 }
                while (index < end) {
                    out.append(if (this[index] == '\n') '\n' else ' ')
                    index++
                }
            }
            startsWith("\"\"\"", index) -> {
                val end = indexOf("\"\"\"", index + 3).let { if (it < 0) length else it + 3 }
                while (index < end) {
                    out.append(if (keepStrings || this[index] == '\n') this[index] else ' ')
                    index++
                }
            }
            char == '"' || char == '\'' -> {
                out.append(if (keepStrings) this[index] else ' ')
                index++
                while (index < length && this[index] != char && this[index] != '\n') {
                    if (this[index] == '\\') {
                        out.append(if (keepStrings) this[index] else ' ')
                        index++
                    }
                    if (index < length) {
                        out.append(if (keepStrings) this[index] else ' ')
                        index++
                    }
                }
                if (index < length && this[index] == char) {
                    out.append(if (keepStrings) this[index] else ' ')
                    index++
                }
            }
            else -> {
                out.append(char)
                index++
            }
        }
    }
    return out.toString()
}
