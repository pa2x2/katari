package app.katari.translation.api.language

import app.katari.language.api.tag.LanguageTag
import app.katari.language.api.tag.closestAmong

data class TranslationLanguagePair(
    val source: LanguageTag,
    val target: LanguageTag,
) {
    init {
        require(source != target) { "Translation language pair must contain different languages" }
    }
}

/**
 * Of these pairs, the one text in [source] is translated to [target] with, null when none is between these languages.
 * Each language is taken as asked for or else as its [closest][closestAmong] variant offered, so an app language of
 * "en-US" is translated to by a provider that lists "en". Providers pick with it what they translate with and pickers
 * what they accept, so that a pair one of them takes is never refused by the other.
 */
fun Iterable<TranslationLanguagePair>.closestTo(source: LanguageTag, target: LanguageTag): TranslationLanguagePair? {
    val offeredSource = source.closestAmong(map { it.source }) ?: return null
    val fromSource = filter { it.source == offeredSource }
    val offeredTarget = target.closestAmong(fromSource.map { it.target }) ?: return null
    return fromSource.first { it.target == offeredTarget }
}

/**
 * Provider-owned language support exposed to Translation selection surfaces.
 *
 * Providers should expose exact pairs when possible, fall back to role-specific
 * language sets when pair topology is unavailable, and use [AnyLanguage] only
 * when they intentionally accept arbitrary determinate BCP-47 tags.
 */
sealed interface TranslationLanguageSupport {
    data class ExactPairs(
        val pairs: Set<TranslationLanguagePair>,
    ) : TranslationLanguageSupport {
        init {
            require(pairs.isNotEmpty()) { "Exact Translation language support must not be empty" }
        }
    }

    data class ByRole(
        val sourceLanguages: Set<LanguageTag>,
        val targetLanguages: Set<LanguageTag>,
    ) : TranslationLanguageSupport {
        init {
            require(sourceLanguages.isNotEmpty()) {
                "Role-based Translation source language support must not be empty"
            }
            require(targetLanguages.isNotEmpty()) {
                "Role-based Translation target language support must not be empty"
            }
        }
    }

    data object AnyLanguage : TranslationLanguageSupport
}

sealed interface TranslationLanguageSupportInspection {
    data class Available(
        val support: TranslationLanguageSupport,
    ) : TranslationLanguageSupportInspection

    data class Unavailable(
        val reason: String? = null,
    ) : TranslationLanguageSupportInspection {
        init {
            require(reason == null || reason.isNotBlank())
        }
    }
}
