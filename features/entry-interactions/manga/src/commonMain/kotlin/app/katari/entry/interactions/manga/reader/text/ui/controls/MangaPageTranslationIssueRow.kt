package app.katari.entry.interactions.manga.reader.text.ui.controls

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.manga.reader.text.translation.MangaPageTranslationIssue
import app.katari.language.api.name.displayName
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.feedback.MessageRow
import app.katari.translation.api.preparation.TranslationSystemSetupReason
import app.katari.translation.api.preparation.TranslationUnavailableReason
import app.katari.translation.ui.presentation.engine.help
import app.katari.translation.ui.presentation.engine.message
import app.katari.translation.ui.presentation.language.TranslationDirectionText
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What keeps translations off the page, with the button that fixes it and, when it is the engine, one to change it. */
@Composable
internal fun MangaPageTranslationIssueRow(
    issue: MangaPageTranslationIssue,
    onFix: (MangaPageTranslationIssue) -> Unit,
    onChangeEngine: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = mangaPageTranslationIssueMessage(issue)
    val fix = mangaPageTranslationIssueAction(issue)
    MessageRow(
        message = { TranslationDirectionText(text = message) },
        modifier = modifier,
        controls = fix?.let {
            {
                if (issue.comesFromEngine) {
                    Button(
                        label = stringResource(MR.strings.translation_change_engine),
                        onClick = onChangeEngine,
                        style = ButtonStyle.Text,
                    )
                }
                Button(label = it, onClick = { onFix(issue) }, style = ButtonStyle.Text)
            }
        },
    )
}

/** Whether another engine is a way on besides the issue's own fix. */
private val MangaPageTranslationIssue.comesFromEngine: Boolean
    get() = when (this) {
        is MangaPageTranslationIssue.EngineFailed,
        is MangaPageTranslationIssue.SetupRequired,
        is MangaPageTranslationIssue.LanguageDataRequired,
        is MangaPageTranslationIssue.DisclosureRequired,
        is MangaPageTranslationIssue.UnsupportedPair,
        -> true
        is MangaPageTranslationIssue.SameLanguage,
        MangaPageTranslationIssue.TargetRequired,
        MangaPageTranslationIssue.SetupInProgress,
        MangaPageTranslationIssue.EngineChoiceRequired,
        MangaPageTranslationIssue.EngineUnsupported,
        is MangaPageTranslationIssue.Unavailable,
        -> false
    }

@Composable
private fun mangaPageTranslationIssueMessage(issue: MangaPageTranslationIssue): String = when (issue) {
    is MangaPageTranslationIssue.SameLanguage ->
        stringResource(MR.strings.reader_text_translation_same_language, issue.language.displayName())
    MangaPageTranslationIssue.TargetRequired -> stringResource(MR.strings.reader_text_translation_target_required)
    is MangaPageTranslationIssue.UnsupportedPair ->
        issue.engineName
            ?.let {
                stringResource(
                    MR.strings.reader_text_translation_unsupported_pair,
                    it,
                    issue.source.displayName(),
                    issue.target.displayName(),
                )
            }
            ?: stringResource(
                MR.strings.reader_text_translation_unsupported_pair_unnamed,
                issue.source.displayName(),
                issue.target.displayName(),
            )
    is MangaPageTranslationIssue.LanguageDataRequired ->
        stringResource(MR.strings.reader_text_translation_language_data, issue.engineName)
    is MangaPageTranslationIssue.SetupRequired -> when (val reason = issue.reason) {
        TranslationSystemSetupReason.ServiceDisabled -> stringResource(MR.strings.translation_service_disabled)
        TranslationSystemSetupReason.LanguageModelsRequired ->
            stringResource(MR.strings.reader_text_translation_language_data, issue.engineName)
        is TranslationSystemSetupReason.ProviderActionRequired -> reason.description
    }
    is MangaPageTranslationIssue.DisclosureRequired ->
        stringResource(MR.strings.translation_engine_not_set_up, issue.engineName)
    MangaPageTranslationIssue.SetupInProgress -> stringResource(MR.strings.translation_setup_in_progress)
    MangaPageTranslationIssue.EngineChoiceRequired -> stringResource(MR.strings.reader_text_translation_engine_required)
    MangaPageTranslationIssue.EngineUnsupported -> stringResource(MR.strings.reader_text_translation_surface)
    is MangaPageTranslationIssue.EngineFailed -> issue.failure.message()
    is MangaPageTranslationIssue.Unavailable -> when (val reason = issue.reason) {
        TranslationUnavailableReason.ServiceMissing -> stringResource(MR.strings.translation_service_missing)
        TranslationUnavailableReason.SystemSettingsUnavailable ->
            stringResource(MR.strings.translation_settings_unavailable)
        is TranslationUnavailableReason.UnsupportedLanguage ->
            stringResource(MR.strings.translation_unsupported_language, reason.language.displayName())
        is TranslationUnavailableReason.UnsupportedLanguagePair -> stringResource(
            MR.strings.translation_unsupported_pair,
            reason.source.displayName(),
            reason.target.displayName(),
        )
        is TranslationUnavailableReason.EngineUnavailable ->
            reason.failure.message()
    }
}

@Composable
private fun mangaPageTranslationIssueAction(issue: MangaPageTranslationIssue): String? = when (issue) {
    is MangaPageTranslationIssue.SameLanguage,
    MangaPageTranslationIssue.TargetRequired,
    -> stringResource(MR.strings.action_choose_language)
    is MangaPageTranslationIssue.UnsupportedPair -> stringResource(MR.strings.action_change)
    is MangaPageTranslationIssue.LanguageDataRequired -> stringResource(MR.strings.action_download)
    is MangaPageTranslationIssue.SetupRequired -> when (issue.reason) {
        TranslationSystemSetupReason.ServiceDisabled -> stringResource(MR.strings.label_settings)
        TranslationSystemSetupReason.LanguageModelsRequired -> stringResource(MR.strings.action_download)
        is TranslationSystemSetupReason.ProviderActionRequired -> stringResource(MR.strings.action_set_up)
    }
    is MangaPageTranslationIssue.DisclosureRequired -> stringResource(MR.strings.action_set_up)
    MangaPageTranslationIssue.SetupInProgress -> null
    MangaPageTranslationIssue.EngineChoiceRequired,
    MangaPageTranslationIssue.EngineUnsupported,
    -> stringResource(MR.strings.action_choose)
    is MangaPageTranslationIssue.EngineFailed -> stringResource(issue.failure.problem.help.label)
    is MangaPageTranslationIssue.Unavailable -> stringResource(MR.strings.translation_change_engine)
}
