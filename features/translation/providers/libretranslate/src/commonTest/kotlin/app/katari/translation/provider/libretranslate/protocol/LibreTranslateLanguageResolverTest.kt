package app.katari.translation.provider.libretranslate.protocol

import app.katari.language.api.tag.LanguageTag
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.request.ResolvedTranslationRoute
import app.katari.translation.provider.server.engine.ServerLanguageCodes
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LibreTranslateLanguageResolverTest {

    @Test
    fun `an app language with a region finds its variant among several the server lists`() {
        // The variants a LibreTranslate server lists
        val resolver = resolver("en", "pt", "pt-BR", "zh-Hans", "zh-Hant")

        resolver.codes(route("ja", "en")) shouldBe null
        resolver.codes(route("zh", "en-US")) shouldBe ServerLanguageCodes("zh-Hans", "en")
        resolver.codes(route("en", "pt-PT")) shouldBe ServerLanguageCodes("en", "pt")
        resolver.codes(route("en-GB", "zh-TW")) shouldBe ServerLanguageCodes("en", "zh-Hant")
        resolver.codes(route("en", "en-US")) shouldBe null
    }

    private fun resolver(vararg codes: String) = LibreTranslateLanguageResolver(
        codes.map { LibreTranslateLanguage(it, it, targets = codes.toSet()) },
    )

    private fun route(source: String, target: String) = ResolvedTranslationRoute(
        LanguageTag.require(source),
        LanguageTag.require(target),
        TranslationEngineId("libretranslate-server"),
    )
}
