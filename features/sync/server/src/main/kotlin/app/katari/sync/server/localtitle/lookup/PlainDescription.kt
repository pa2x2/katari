package app.katari.sync.server.localtitle.lookup

/** A description as sites have people write it, in Markdown with some HTML, as the plain text the apps show. */
internal fun plainDescription(text: String): String? = text
    .replace("\r\n", "\n")
    // Under such a line Open Library's have lists of the book's editions
    .substringBefore("\n-----")
    .replace(SPOILER, "")
    .replace(LINE_BREAK, "\n")
    .replace(TAG, "")
    .replace(LINK, "$1")
    .replace(LINK_ADDRESS, "")
    .replace(EMPHASIS, "$2")
    .replace(ENTITY) { entity -> entityText(entity.groupValues[1]) ?: entity.value }
    .lines().joinToString("\n", transform = String::trim)
    .replace(EMPTY_LINES, "\n\n")
    .trim()
    .ifEmpty { null }

private fun entityText(name: String): String? = when {
    name.startsWith("#x") -> name.drop(2).toIntOrNull(16)
    name.startsWith("#") -> name.drop(1).toIntOrNull()
    else -> ENTITIES[name]?.code
}?.takeIf(Character::isValidCodePoint)?.let(Character::toString)

private val SPOILER = Regex("~!.*?!~", RegexOption.DOT_MATCHES_ALL)
private val LINE_BREAK = Regex("<br ?/?>\n?", RegexOption.IGNORE_CASE)
private val TAG = Regex("</?[a-zA-Z][^>]*>")
private val LINK = Regex("""\[([^]]+)](?:\([^)]*\)|\[[^]]*])""")
private val LINK_ADDRESS = Regex("""(?m)^ *\[[^]]+]: ?\S+.*$""")
private val EMPHASIS = Regex("""(\*{1,3}|_{2,3})(?=\S)(.+?)(?<=\S)\1""")
private val ENTITY = Regex("&(#x?[0-9a-fA-F]+|[a-z]+);")
private val EMPTY_LINES = Regex("\n{3,}")

private val ENTITIES = mapOf(
    "amp" to '&',
    "lt" to '<',
    "gt" to '>',
    "quot" to '"',
    "apos" to '\'',
    "nbsp" to ' ',
    "lsquo" to '‘',
    "rsquo" to '’',
    "ldquo" to '“',
    "rdquo" to '”',
    "ndash" to '–',
    "mdash" to '—',
    "hellip" to '…',
)
