package app.katari.subtitlesearch.runtime.language

import app.katari.language.api.tag.LanguageTag
import app.katari.language.api.tag.closestAmong
import java.util.Locale

/**
 * The language of [offered] closest to [locale], so the app in "en-US" searches in "en", in "zh-TW" in traditional
 * Chinese, and in "pt" in the first Portuguese the services keep.
 */
internal fun closestOffered(locale: Locale, offered: List<LanguageTag>): LanguageTag? =
    LanguageTag.parse(locale.toLanguageTag())?.closestAmong(offered)
