package app.katari.text.recognition.api.configuration

import tachiyomi.core.common.preference.ProfilePreferenceKeyPattern

/**
 * Where a profile keeps its [TextRecognitionConfiguration]: the provider's ID, the languages with an override, and
 * one selection per such language, under [SELECTION]'s key for the language.
 */
object TextRecognitionPreferenceKeys {
    const val PROVIDER = "text_recognition_provider"
    const val OVERRIDE_LANGUAGES = "text_recognition_override_languages"
    val SELECTION = ProfilePreferenceKeyPattern.Prefix("text_recognition_pipeline_")
}
