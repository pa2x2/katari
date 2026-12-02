package app.katari.translation.ui.picker.language

import app.katari.language.api.name.LanguageName
import app.katari.language.api.name.languageNames
import app.katari.language.api.tag.LanguageTag
import app.katari.translation.api.language.TranslationLanguageSupport
import java.util.Locale

fun translationLanguageOptions(
    availableLocales: Array<Locale> = Locale.getAvailableLocales(),
    displayLocale: Locale = Locale.getDefault(),
): List<LanguageName> = languageNames(
    tags = availableLocales.mapNotNull { locale ->
        val candidate = if (locale.script.isBlank()) locale.language else "${locale.language}-${locale.script}"
        LanguageTag.parse(candidate)
    },
    displayLocale = displayLocale,
)

fun translationLanguageOptions(
    support: TranslationLanguageSupport,
    role: TranslationLanguageRole,
    counterpart: LanguageTag?,
    availableLocales: Array<Locale> = Locale.getAvailableLocales(),
    displayLocale: Locale = Locale.getDefault(),
): List<LanguageName> {
    if (support == TranslationLanguageSupport.AnyLanguage) {
        return translationLanguageOptions(availableLocales, displayLocale)
    }
    return languageNames(
        tags = support.selectableLanguages(role, counterpart),
        displayLocale = displayLocale,
    )
}

fun TranslationLanguageSupport.selectableLanguages(
    role: TranslationLanguageRole,
    counterpart: LanguageTag?,
): Set<LanguageTag> {
    return when (this) {
        is TranslationLanguageSupport.ExactPairs -> when (role) {
            TranslationLanguageRole.Source ->
                pairs
                    .mapTo(mutableSetOf(), { it.source })
            TranslationLanguageRole.Target ->
                pairs
                    .filter { counterpart == null || it.source == counterpart }
                    .mapTo(mutableSetOf(), { it.target })
                    .ifEmpty { pairs.mapTo(mutableSetOf(), { it.target }) }
        }
        is TranslationLanguageSupport.ByRole -> when (role) {
            TranslationLanguageRole.Source -> sourceLanguages
            TranslationLanguageRole.Target -> targetLanguages
        }
        TranslationLanguageSupport.AnyLanguage -> emptySet()
    }
}

/**
 * Target languages the engine offers only from sources other than [counterpart], so a picker can list them with
 * the reason instead of leaving them out.
 *
 * Sources are never unpairable: they describe the text, so a source the current target cannot be reached from is
 * still a valid choice. When the engine cannot translate from [counterpart] at all, every target is already
 * offered and none is reported here.
 */
fun TranslationLanguageSupport.unpairableLanguages(
    role: TranslationLanguageRole,
    counterpart: LanguageTag?,
): Set<LanguageTag> {
    if (this !is TranslationLanguageSupport.ExactPairs || role != TranslationLanguageRole.Target) return emptySet()
    if (counterpart == null) return emptySet()
    return pairs.mapTo(mutableSetOf()) { it.target } - selectableLanguages(role, counterpart) - counterpart
}

fun TranslationLanguageSupport.supportsPair(
    source: LanguageTag,
    target: LanguageTag,
): Boolean {
    if (source == target) return false
    return when (this) {
        is TranslationLanguageSupport.ExactPairs ->
            pairs.any { it.source == source && it.target == target }
        is TranslationLanguageSupport.ByRole ->
            source in sourceLanguages && target in targetLanguages
        TranslationLanguageSupport.AnyLanguage -> true
    }
}

fun TranslationLanguageSupport.supportsSelection(
    role: TranslationLanguageRole,
    language: LanguageTag,
    counterpart: LanguageTag?,
): Boolean {
    return this == TranslationLanguageSupport.AnyLanguage ||
        language in selectableLanguages(role, counterpart)
}

enum class TranslationLanguageRole {
    Source,
    Target,
}
