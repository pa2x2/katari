package app.katari.language.api.name

import app.katari.language.api.tag.LanguageTag
import java.text.Collator
import java.util.Locale

/**
 * A language as every list and label in the app names it: [name] in the app's language, and [nativeName] in the
 * language itself, so whoever knows it by either name finds it. Lists order by [name] ([languageNameOrder]) and search
 * both ([matching]).
 */
data class LanguageName(
    val tag: LanguageTag,
    val name: String,
    /** The language written in itself; null when it reads the same as [name] or the runtime has no name for it. */
    val nativeName: String?,
)

fun LanguageTag.languageName(displayLocale: Locale = Locale.getDefault()): LanguageName {
    val locale = Locale.forLanguageTag(value)
    val name = locale.nameIn(displayLocale) ?: value
    val nativeName = locale.nameIn(locale)
        ?.takeUnless { it.equals(name, ignoreCase = true) || it.equals(value, ignoreCase = true) }
    return LanguageName(tag = this, name = name, nativeName = nativeName)
}

fun LanguageTag.displayName(displayLocale: Locale = Locale.getDefault()): String = languageName(displayLocale).name

/** The names of [tags], each once, in [languageNameOrder]. */
fun languageNames(
    tags: Collection<LanguageTag>,
    displayLocale: Locale = Locale.getDefault(),
): List<LanguageName> = tags
    .distinct()
    .map { it.languageName(displayLocale) }
    .sortedWith(languageNameOrder(displayLocale))

/**
 * Alphabetical by the name in [displayLocale], as its readers sort, so a language sits where its name puts it rather
 * than with the others written in its script.
 */
fun languageNameOrder(displayLocale: Locale = Locale.getDefault()): Comparator<LanguageName> {
    val collator = Collator.getInstance(displayLocale)
    return compareBy<LanguageName, String>(collator) { it.name }.thenBy { it.tag.value }
}

// Locale names start lower-case in many languages ("japonais"), which reads as a fragment at the head of a row.
private fun Locale.nameIn(displayLocale: Locale): String? = getDisplayName(displayLocale)
    .takeUnless(String::isBlank)
    ?.replaceFirstChar { it.titlecase(displayLocale) }

/** The script with the ISO 15924 [code], such as "Cyrl", in the app's language. */
fun scriptName(code: String, displayLocale: Locale = Locale.getDefault()): String =
    Locale.Builder().setScript(code).build().getDisplayScript(displayLocale)
        .replaceFirstChar { it.titlecase(displayLocale) }

/**
 * The native name and the tag, for a picker's second line where the tag tells apart languages named alike. The picker
 * joins them: the sync server uses this module too, and the app's texts would bring it Compose.
 */
fun LanguageName.nativeNameAndTag(): List<String> = listOfNotNull(nativeName, tag.value)
