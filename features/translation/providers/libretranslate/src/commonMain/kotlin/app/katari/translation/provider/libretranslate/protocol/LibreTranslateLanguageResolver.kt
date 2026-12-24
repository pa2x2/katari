package app.katari.translation.provider.libretranslate.protocol

import app.katari.language.api.tag.LanguageTag
import app.katari.translation.api.language.TranslationLanguagePair
import app.katari.translation.api.language.TranslationLanguageSupport
import app.katari.translation.api.language.TranslationLanguageSupportInspection
import app.katari.translation.api.language.closestTo
import app.katari.translation.api.request.ResolvedTranslationRoute
import app.katari.translation.provider.server.engine.ServerLanguageCodes
import app.katari.translation.provider.server.engine.ServerLanguages

/** Names languages the way a server does, for the pairs it lists. */
internal class LibreTranslateLanguageResolver(
    languages: List<LibreTranslateLanguage>,
) : ServerLanguages {
    private val pairs: Map<TranslationLanguagePair, ServerLanguageCodes> = languages.pairs()

    override val isEmpty: Boolean = languages.isEmpty()

    override fun codes(route: ResolvedTranslationRoute): ServerLanguageCodes? =
        pairs.keys.closestTo(route.sourceLanguage, route.targetLanguage)?.let(pairs::getValue)

    override fun languageSupport(): TranslationLanguageSupportInspection = if (pairs.isEmpty()) {
        TranslationLanguageSupportInspection.Unavailable(
            "Provider reported no supported translation language pairs",
        )
    } else {
        TranslationLanguageSupportInspection.Available(TranslationLanguageSupport.ExactPairs(pairs.keys))
    }

    private fun List<LibreTranslateLanguage>.pairs(): Map<TranslationLanguagePair, ServerLanguageCodes> {
        val listed = mapNotNull { language -> LanguageTag.parse(language.code)?.let { it to language } }.toMap()
        return buildMap {
            listed.forEach { (sourceTag, source) ->
                source.targets.mapNotNull(LanguageTag::parse).forEach { targetTag ->
                    val target = listed[targetTag]
                    if (target != null && targetTag != sourceTag) {
                        put(
                            TranslationLanguagePair(sourceTag, targetTag),
                            ServerLanguageCodes(source.code, target.code),
                        )
                    }
                }
            }
        }
    }
}
