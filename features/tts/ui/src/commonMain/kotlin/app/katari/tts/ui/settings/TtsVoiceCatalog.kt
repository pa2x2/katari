package app.katari.tts.ui.settings

import app.katari.language.api.name.LanguageName
import app.katari.language.api.name.languageNames
import app.katari.language.api.tag.LanguageTag
import app.katari.tts.api.provider.TtsVoiceProcessing
import app.katari.tts.api.voice.TtsVoice
import java.util.Locale

fun ttsLanguageOptions(
    voices: List<TtsVoice>,
    excludedLanguages: Set<LanguageTag> = emptySet(),
    locale: Locale = Locale.getDefault(),
): List<LanguageName> = ttsLanguageOptions(
    voices = voices,
    includeVoice = { true },
    excludedLanguages = excludedLanguages,
    locale = locale,
)

fun ttsLanguageOptions(
    voices: List<TtsVoice>,
    allowNetworkVoices: Boolean,
    excludedLanguages: Set<LanguageTag> = emptySet(),
    locale: Locale = Locale.getDefault(),
): List<LanguageName> = ttsLanguageOptions(
    voices = voices,
    includeVoice = { allowNetworkVoices || it.processing != TtsVoiceProcessing.NetworkRequired },
    excludedLanguages = excludedLanguages,
    locale = locale,
)

private fun ttsLanguageOptions(
    voices: List<TtsVoice>,
    includeVoice: (TtsVoice) -> Boolean,
    excludedLanguages: Set<LanguageTag>,
    locale: Locale,
): List<LanguageName> {
    return languageNames(
        tags = voices.filter(includeVoice).map(TtsVoice::language) - excludedLanguages,
        displayLocale = locale,
    )
}

fun List<TtsVoice>.compatibleWith(language: LanguageTag): List<TtsVoice> {
    val requested = Locale.forLanguageTag(language.value)
    return filter { voice ->
        val candidate = Locale.forLanguageTag(voice.language.value)
        voice.language == language || candidate.language == requested.language
    }.sortedWith(
        compareBy<TtsVoice>(
            { it.processing == TtsVoiceProcessing.NetworkRequired },
            { it.name.lowercase(Locale.ROOT) },
            { it.id.value },
        ),
    )
}

fun List<TtsVoice>.supports(
    language: LanguageTag,
    allowNetworkVoices: Boolean,
): Boolean = compatibleWith(language).any { voice ->
    allowNetworkVoices || voice.processing != TtsVoiceProcessing.NetworkRequired
}
