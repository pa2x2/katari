package app.katari.entry.interactions.manga.reader.text.ui

import app.katari.entry.interactions.manga.reader.text.translation.MangaPageTranslationIssue
import app.katari.translation.ui.presentation.TranslationSessionExternalAction
import app.katari.translation.ui.presentation.engine.help
import app.katari.translation.ui.session.TranslationSessionHostCoordinator

/**
 * Starts the fix for [issue] over the reader: a picker, the engine's download or setup, [askDisclosure] for a
 * disclosure the user must read first, or [retry] after the engine failed.
 */
internal fun TranslationSessionHostCoordinator.fixPageTranslation(
    issue: MangaPageTranslationIssue,
    askDisclosure: (MangaPageTranslationIssue.DisclosureRequired) -> Unit,
    retry: () -> Unit,
) {
    val action = when (issue) {
        is MangaPageTranslationIssue.SameLanguage,
        MangaPageTranslationIssue.TargetRequired,
        is MangaPageTranslationIssue.UnsupportedPair,
        -> TranslationSessionExternalAction.ChooseTargetLanguage
        is MangaPageTranslationIssue.LanguageDataRequired ->
            TranslationSessionExternalAction.DownloadModels(issue.engine, issue.models)
        is MangaPageTranslationIssue.SetupRequired -> TranslationSessionExternalAction.OpenSetup(issue.engine)
        MangaPageTranslationIssue.EngineChoiceRequired,
        MangaPageTranslationIssue.EngineUnsupported,
        is MangaPageTranslationIssue.Unavailable,
        -> TranslationSessionExternalAction.ChooseEngine
        is MangaPageTranslationIssue.DisclosureRequired -> return askDisclosure(issue)
        is MangaPageTranslationIssue.EngineFailed ->
            return issue.failure.help(act = { handleExternalAction(it) {} }, retry = retry)
        MangaPageTranslationIssue.SetupInProgress -> return
    }
    handleExternalAction(action) {}
}
