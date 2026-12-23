package app.katari.entry.interactions.manga.reader.text.translation

import app.katari.language.api.tag.LanguageTag
import app.katari.translation.api.engine.TranslationEngineFailure
import app.katari.translation.api.preparation.TranslationPreparation
import app.katari.translation.api.preparation.TranslationSystemSetupReason
import app.katari.translation.api.preparation.TranslationTargetChoiceReason
import app.katari.translation.api.preparation.TranslationUnavailableReason

/** Why translations cannot be drawn on pages, each with the fix the reader offers for it. */
internal sealed interface MangaPageTranslationIssue {
    /** The page is already in [language], the target; another target is chosen. */
    data class SameLanguage(val language: LanguageTag) : MangaPageTranslationIssue

    /** There is no target to translate into; one is chosen. */
    data object TargetRequired : MangaPageTranslationIssue

    /** The engine, named [engineName] when known, has no [source] → [target] pair; another target is chosen. */
    data class UnsupportedPair(
        val engineName: String?,
        val source: LanguageTag,
        val target: LanguageTag,
    ) : MangaPageTranslationIssue

    /** The engine needs language data downloaded. */
    data class LanguageDataRequired(val engineName: String) : MangaPageTranslationIssue

    /** The engine needs setup it performs itself, such as Android's own language-data prompt. */
    data class SetupRequired(
        val engineName: String,
        val reason: TranslationSystemSetupReason,
    ) : MangaPageTranslationIssue

    /** The engine needs the user to accept how it handles text before it is used. */
    data class DisclosureRequired(val engineName: String) : MangaPageTranslationIssue

    /** The engine is setting itself up; translations resume once it is done. */
    data object SetupInProgress : MangaPageTranslationIssue

    /** No engine is configured or the chosen one is unavailable; an engine is chosen. */
    data object EngineChoiceRequired : MangaPageTranslationIssue

    /** The engine opens its own surface or needs an action per text, so nothing can be drawn; an engine is chosen. */
    data object EngineUnsupported : MangaPageTranslationIssue

    /** The engine can't be used now, or failed to translate a page. */
    data class EngineFailed(val failure: TranslationEngineFailure) : MangaPageTranslationIssue

    /** Android doesn't translate for the engine; another engine is chosen. */
    data class Unavailable(val reason: TranslationUnavailableReason) : MangaPageTranslationIssue
}

/** Whether translating again as things are may work: the engine failed or was out of reach, and nothing is missing. */
internal val MangaPageTranslationIssue.mayPass: Boolean
    get() = (this as? MangaPageTranslationIssue.EngineFailed)?.failure?.problem?.mayPass == true

/** Whether translation can't start until the person has settled something, which the setup sheet lists. */
internal val MangaPageTranslationIssue.needsSetup: Boolean
    get() = when (this) {
        MangaPageTranslationIssue.TargetRequired,
        MangaPageTranslationIssue.EngineChoiceRequired,
        is MangaPageTranslationIssue.LanguageDataRequired,
        is MangaPageTranslationIssue.SetupRequired,
        is MangaPageTranslationIssue.DisclosureRequired,
        -> true
        is MangaPageTranslationIssue.SameLanguage,
        is MangaPageTranslationIssue.UnsupportedPair,
        MangaPageTranslationIssue.SetupInProgress,
        MangaPageTranslationIssue.EngineUnsupported,
        is MangaPageTranslationIssue.EngineFailed,
        is MangaPageTranslationIssue.Unavailable,
        -> false
    }

/**
 * The issue that keeps [preparation] from translating page text, or null when page text can still be translated or
 * skipped. The overlay engine is named [engineName] when known.
 */
internal fun TranslationPreparation.pageTranslationIssue(engineName: String?): MangaPageTranslationIssue? =
    when (this) {
        is TranslationPreparation.Ready,
        is TranslationPreparation.Rejected,
        -> null
        // Page text is always translated from the language pages were read in.
        is TranslationPreparation.SourceUndetermined -> MangaPageTranslationIssue.TargetRequired
        is TranslationPreparation.TargetLanguageRequired -> when (reason) {
            TranslationTargetChoiceReason.NoDefaultTarget -> MangaPageTranslationIssue.TargetRequired
            TranslationTargetChoiceReason.SourceEqualsTarget ->
                sourceLanguage
                    ?.let(MangaPageTranslationIssue::SameLanguage)
                    ?: MangaPageTranslationIssue.TargetRequired
        }
        is TranslationPreparation.ModelDownloadRequired ->
            MangaPageTranslationIssue.LanguageDataRequired(presentation.engineName)
        is TranslationPreparation.SystemSetupRequired ->
            MangaPageTranslationIssue.SetupRequired(presentation.engineName, reason)
        is TranslationPreparation.ProviderDisclosureRequired ->
            MangaPageTranslationIssue.DisclosureRequired(presentation.engineName)
        is TranslationPreparation.SetupInProgress -> MangaPageTranslationIssue.SetupInProgress
        is TranslationPreparation.EngineChoiceRequired -> MangaPageTranslationIssue.EngineChoiceRequired
        is TranslationPreparation.Unavailable -> when (val reason = reason) {
            is TranslationUnavailableReason.UnsupportedLanguagePair ->
                MangaPageTranslationIssue.UnsupportedPair(engineName, reason.source, reason.target)
            is TranslationUnavailableReason.EngineUnavailable -> MangaPageTranslationIssue.EngineFailed(reason.failure)
            TranslationUnavailableReason.ServiceMissing,
            TranslationUnavailableReason.SystemSettingsUnavailable,
            is TranslationUnavailableReason.UnsupportedLanguage,
            -> MangaPageTranslationIssue.Unavailable(reason)
        }
    }
