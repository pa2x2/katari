package app.katari.gradle.platformparity

/*
 * Reading Kotlin source text that `withoutCommentsAndStrings` has blanked, as the source rules do: brackets in it are
 * code's own.
 */

/** The index of the `{` opening the body of the declaration whose header starts at [from], outside any brackets. */
internal fun String.bodyStart(from: Int): Int? {
    var depth = 0
    for (index in from until length) {
        when (this[index]) {
            '(', '[' -> depth++
            ')', ']' -> depth--
            '{' -> if (depth == 0) return index
            '}' -> return null
        }
        if (depth == 0 && startsWith("\n\n", index)) return null
    }
    return null
}

/** The range strictly inside the [open] bracket at or after [from] and its matching [close]. */
internal fun String.bracketed(from: Int, open: Char, close: Char): IntRange {
    val start = indexOf(open, from)
    if (start < 0) return IntRange.EMPTY
    var depth = 0
    for (index in start until length) {
        when (this[index]) {
            open -> depth++
            close -> if (--depth == 0) return start + 1 until index
        }
    }
    return start + 1 until length
}

internal fun String.lineNumberAt(offset: Int): Int = 1 + (0 until offset).count { this[it] == '\n' }

/** Whether the repository path names a file of a test source set, such as `src/desktopTest/`. */
internal fun String.isTestSource(): Boolean =
    substringAfter("/src/", missingDelimiterValue = "").substringBefore("/").contains("test", ignoreCase = true)
