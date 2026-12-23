package app.katari.entry.interactions.manga.reader.text.ui

import app.katari.entry.interactions.manga.reader.text.translation.MangaPageTranslationIssue
import app.katari.translation.ui.presentation.TranslationSessionExternalAction
import app.katari.translation.ui.presentation.engine.help
import app.katari.translation.ui.session.TranslationSessionHostCoordinator

/**
 * Starts the fix for [issue] over the reader: a picker, the list of what is missing ([setUp]), or [retry] after the
 * engine failed.
 */
internal fun TranslationSessionHostCoordinator.fixPageTranslation(
    issue: MangaPageTranslationIssue,
    setUp: () -> Unit,
    retry: () -> Unit,
) {
    val action = when (issue) {
        is MangaPageTranslationIssue.SameLanguage,
        is MangaPageTranslationIssue.UnsupportedPair,
        -> TranslationSessionExternalAction.ChooseTargetLanguage
        MangaPageTranslationIssue.TargetRequired,
        MangaPageTranslationIssue.EngineChoiceRequired,
        is MangaPageTranslationIssue.LanguageDataRequired,
        is MangaPageTranslationIssue.SetupRequired,
        is MangaPageTranslationIssue.DisclosureRequired,
        -> return setUp()
        MangaPageTranslationIssue.EngineUnsupported,
        is MangaPageTranslationIssue.Unavailable,
        -> TranslationSessionExternalAction.ChooseEngine
        is MangaPageTranslationIssue.EngineFailed ->
            return issue.failure.help(act = { handleExternalAction(it) {} }, retry = retry)
        MangaPageTranslationIssue.SetupInProgress -> return
    }
    handleExternalAction(action) {}
}
