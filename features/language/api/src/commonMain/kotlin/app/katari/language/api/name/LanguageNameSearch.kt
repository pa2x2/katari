package app.katari.language.api.name

import java.text.Normalizer

/**
 * The names matching [query] in either of their names or their tag. Accents and case are ignored, so "espanol" finds
 * "Español".
 */
fun List<LanguageName>.matching(query: String): List<LanguageName> {
    val normalizedQuery = query.trim().normalizedForSearch()
    if (normalizedQuery.isEmpty()) return this
    return filter { it.matches(normalizedQuery) }
}

fun LanguageName.matches(query: String): Boolean {
    val normalizedQuery = query.trim().normalizedForSearch()
    return normalizedQuery.isEmpty() || matchesNormalized(normalizedQuery)
}

private fun LanguageName.matchesNormalized(normalizedQuery: String): Boolean =
    name.normalizedForSearch().contains(normalizedQuery) ||
        nativeName?.normalizedForSearch()?.contains(normalizedQuery) == true ||
        tag.value.contains(normalizedQuery, ignoreCase = true)

private fun String.normalizedForSearch(): String = Normalizer
    .normalize(this, Normalizer.Form.NFD)
    .replace(diacriticalMarks, "")
    .lowercase()

private val diacriticalMarks = Regex("\\p{Mn}+")
