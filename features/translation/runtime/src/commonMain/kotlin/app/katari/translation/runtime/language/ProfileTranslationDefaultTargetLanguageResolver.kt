package app.katari.translation.runtime.language

import app.katari.language.api.tag.LanguageTag
import app.katari.translation.api.language.TranslationDefaultTarget
import app.katari.translation.api.request.TranslationTargetLanguageSelection
import app.katari.translation.runtime.feature.TranslationDefaultTargetLanguageResolver
import app.katari.translation.runtime.preference.ProfileTranslationPreferences

internal class ProfileTranslationDefaultTargetLanguageResolver(
    private val preferences: ProfileTranslationPreferences,
    private val effectiveUiLanguage: () -> String?,
) : TranslationDefaultTargetLanguageResolver {
    override fun resolve(): TranslationDefaultTarget? {
        return when (val selection = preferences.targetLanguage.get()) {
            TranslationTargetLanguageSelection.Default ->
                effectiveUiLanguage()
                    ?.let(LanguageTag::parse)
                    ?.let { TranslationDefaultTarget(it, followsAppLanguage = true) }

            is TranslationTargetLanguageSelection.Explicit ->
                TranslationDefaultTarget(selection.language, followsAppLanguage = false)
        }
    }
}
