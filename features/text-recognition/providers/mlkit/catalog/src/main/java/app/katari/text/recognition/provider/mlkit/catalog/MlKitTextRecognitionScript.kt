package app.katari.text.recognition.provider.mlkit.catalog

import app.katari.language.api.tag.LanguageTag

/**
 * ML Kit text recognition models, one per script. Google Play services downloads each model on request.
 *
 * @property code the ISO 15924 code of the script.
 * @property spaced whether words are separated by spaces, so lines of one region are joined with a space.
 */
enum class MlKitTextRecognitionScript(
    val code: String,
    languageCodes: List<String>,
    val spaced: Boolean = true,
) {
    Latin(
        code = "Latn",
        languageCodes = listOf(
            "en", "fr", "de", "es", "it", "pt", "nl", "pl", "sv", "da", "no", "fi", "cs", "sk", "sl", "hr", "hu", "ro",
            "tr", "id", "ms", "vi", "tl", "ca", "et", "lv", "lt",
        ),
    ),
    Japanese(code = "Jpan", languageCodes = listOf("ja"), spaced = false),
    Chinese(code = "Hani", languageCodes = listOf("zh"), spaced = false),
    Korean(code = "Kore", languageCodes = listOf("ko")),
    Devanagari(code = "Deva", languageCodes = listOf("hi", "mr", "ne", "sa")),
    ;

    val languages: Set<LanguageTag> = languageCodes.map(LanguageTag::require).toSet()

    companion object {
        fun forLanguage(language: LanguageTag): MlKitTextRecognitionScript? {
            val primary = language.value.substringBefore('-')
            return entries.firstOrNull { script -> script.languages.any { it.value == primary } }
        }
    }
}
