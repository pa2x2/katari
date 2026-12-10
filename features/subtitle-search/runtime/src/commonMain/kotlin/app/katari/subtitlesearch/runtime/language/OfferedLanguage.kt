package app.katari.subtitlesearch.runtime.language

import app.katari.language.api.tag.LanguageTag
import java.util.Locale

/**
 * The language of [offered] closest to [locale]: the same tag, or else the first with the same language, so the app in
 * "en-US" searches in "en" and in "pt" searches in the first Portuguese the services keep.
 */
internal fun closestOffered(locale: Locale, offered: List<LanguageTag>): LanguageTag? {
    val tag = LanguageTag.parse(locale.toLanguageTag()) ?: return null
    return offered.firstOrNull { it == tag }
        ?: offered.firstOrNull { Locale.forLanguageTag(it.value).language == locale.language }
}
