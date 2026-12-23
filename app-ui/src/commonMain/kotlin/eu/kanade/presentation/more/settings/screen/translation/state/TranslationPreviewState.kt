package eu.kanade.presentation.more.settings.screen.translation.state

import app.katari.language.api.tag.LanguageTag
import app.katari.translation.api.language.TranslationDefaultTarget
import java.util.Locale

/** The try-out: [text] in [sourceLanguage], translated with the profile's own [engine] and [targetLanguage]. */
data class TranslationPreviewState(
    val text: String,
    val sourceLanguage: LanguageTag,
    val targetLanguage: LanguageTag,
    val targetFollowsApp: Boolean,
    val engine: TranslationEngineChoice,
) {
    /** Translates into [target] from here on, starting over with a sample when the text is already in that language. */
    fun into(target: TranslationDefaultTarget): TranslationPreviewState {
        val same = target.language.languageCode() == sourceLanguage.languageCode()
        val sample = if (same) TranslationSample.outside(target.language) else null
        return copy(
            text = sample?.text ?: text,
            sourceLanguage = sample?.language ?: sourceLanguage,
            targetLanguage = target.language,
            targetFollowsApp = target.followsAppLanguage,
        )
    }

    companion object {
        fun initial(target: TranslationDefaultTarget): TranslationPreviewState {
            val sample = TranslationSample.outside(target.language)
            return TranslationPreviewState(
                text = sample.text,
                sourceLanguage = sample.language,
                targetLanguage = target.language,
                targetFollowsApp = target.followsAppLanguage,
                engine = TranslationEngineChoice.Checking,
            )
        }
    }
}

private enum class TranslationSample(val language: LanguageTag, val text: String) {
    English(LanguageTag.require("en"), "Hello, world"),
    French(LanguageTag.require("fr"), "Bonjour tout le monde"),
    ;

    companion object {
        /** A sample that translating into [target] does something to. */
        fun outside(target: LanguageTag): TranslationSample =
            entries.first { it.language.languageCode() != target.languageCode() }
    }
}

private fun LanguageTag.languageCode(): String = Locale.forLanguageTag(value).language
