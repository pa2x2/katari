package app.katari.subtitlesearch.provider.opensubtitles.protocol

import app.katari.language.api.tag.LanguageTag

/**
 * The languages OpenSubtitles keeps subtitles in, by its own codes, as its `/infos/languages` listed them on
 * 2026-12-10. Most codes are ISO 639-1; the others are its own, given here as the BCP-47 tag of what they stand for.
 * "ze", Chinese and English in one file, is left out: no single language names it.
 */
internal object OpenSubtitlesLanguages {
    private val tagsByCode: Map<String, LanguageTag> = mapOf(
        "ab" to "ab",
        "af" to "af",
        "sq" to "sq",
        "am" to "am",
        "ar" to "ar",
        "an" to "an",
        "hy" to "hy",
        "as" to "as",
        "at" to "ast", // Asturian
        "az-az" to "az", // Azerbaijani
        "eu" to "eu",
        "be" to "be",
        "bn" to "bn",
        "bs" to "bs",
        "br" to "br",
        "bg" to "bg",
        "my" to "my",
        "ca" to "ca",
        "zh-ca" to "yue", // Chinese (Cantonese)
        "zh-cn" to "zh-Hans", // Chinese (simplified)
        "zh-tw" to "zh-Hant", // Chinese (traditional)
        "hr" to "hr",
        "cs" to "cs",
        "da" to "da",
        "pr" to "prs", // Dari
        "nl" to "nl",
        "en" to "en",
        "eo" to "eo",
        "et" to "et",
        "ex" to "ext", // Extremaduran
        "fi" to "fi",
        "fr" to "fr",
        "gd" to "gd",
        "gl" to "gl",
        "ka" to "ka",
        "de" to "de",
        "el" to "el",
        "he" to "he",
        "hi" to "hi",
        "hu" to "hu",
        "is" to "is",
        "ig" to "ig",
        "id" to "id",
        "ia" to "ia",
        "ga" to "ga",
        "it" to "it",
        "ja" to "ja",
        "kn" to "kn",
        "kk" to "kk",
        "km" to "km",
        "ko" to "ko",
        "ku" to "ku",
        "lv" to "lv",
        "lt" to "lt",
        "lb" to "lb",
        "mk" to "mk",
        "ms" to "ms",
        "ml" to "ml",
        "ma" to "mni", // Manipuri
        "mr" to "mr",
        "mn" to "mn",
        "me" to "cnr", // Montenegrin
        "nv" to "nv",
        "ne" to "ne",
        "se" to "se",
        "no" to "no",
        "oc" to "oc",
        "or" to "or",
        "fa" to "fa",
        "pl" to "pl",
        "pt-pt" to "pt-PT", // Portuguese
        "pt-br" to "pt-BR", // Portuguese (BR)
        "pm" to "pt-MZ", // Portuguese (MZ)
        "ps" to "ps",
        "ro" to "ro",
        "ru" to "ru",
        "sx" to "sat", // Santali
        "sr" to "sr",
        "sd" to "sd",
        "si" to "si",
        "sk" to "sk",
        "sl" to "sl",
        "so" to "so",
        "az-zb" to "azb", // South Azerbaijani
        "es" to "es",
        "sp" to "es-ES", // Spanish (EU)
        "ea" to "es-419", // Spanish (LA)
        "sw" to "sw",
        "sv" to "sv",
        "sy" to "syr", // Syriac
        "tl" to "tl",
        "ta" to "ta",
        "tt" to "tt",
        "te" to "te",
        "tm-td" to "tet", // Tetum
        "th" to "th",
        "tp" to "tok", // Toki Pona
        "tr" to "tr",
        "tk" to "tk",
        "uk" to "uk",
        "ur" to "ur",
        "uz" to "uz",
        "vi" to "vi",
        "cy" to "cy",
    ).mapValues { (_, tag) -> LanguageTag.require(tag) }

    private val codesByTag: Map<LanguageTag, String> =
        tagsByCode.entries.associate { (code, tag) -> tag to code } + aliases()

    val tags: List<LanguageTag> = tagsByCode.values.toList()

    fun tag(code: String): LanguageTag? = tagsByCode[code.lowercase()]

    fun code(tag: LanguageTag): String? = codesByTag[tag]

    // Chinese is asked for by region as often as by script.
    private fun aliases(): Map<LanguageTag, String> = mapOf(
        "zh-CN" to "zh-cn",
        "zh-SG" to "zh-cn",
        "zh-TW" to "zh-tw",
        "zh-HK" to "zh-tw",
    ).mapKeys { (tag, _) -> LanguageTag.require(tag) }
}
