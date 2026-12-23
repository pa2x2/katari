package tachiyomi.domain.entry.service.duplicate

/**
 * The other names a source lists inside a [description], as many do that have no field for them: after a label such as
 * "Alternative titles:", on its line or on the lines below it up to a blank one. Sources write the label in their
 * language, so it is known by the parts those words share.
 */
internal fun namesListedIn(description: String): List<String> {
    val label = LABEL.find(description) ?: return emptyList()
    return description.substring(label.range.last + 1)
        .trimStart(::isMarkup)
        .lineSequence()
        .takeWhile(String::isNotBlank)
        .flatMap(::namesOn)
        .map { it.trim(::isMarkup) }
        .filter(String::isNotEmpty)
        .toList()
}

private fun namesOn(line: String): List<String> {
    val names = line.split(SEPARATOR)
    // A comma may as well be part of a name, so such a line also counts whole
    return if (names.size == 1 && ", " in line) names + line.split(", ") else names
}

private fun isMarkup(char: Char): Boolean = char.isWhitespace() || char in "*_-•·"

private val LABEL = Regex(
    """^[^:：\n]{0,20}(altern|альтерн|associated name|other name|also known|synonym|tên khác|別名|别名)[^:：\n]{0,20}[:：]""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
)
private val SEPARATOR = Regex("""\s/\s|[;|•]""")
