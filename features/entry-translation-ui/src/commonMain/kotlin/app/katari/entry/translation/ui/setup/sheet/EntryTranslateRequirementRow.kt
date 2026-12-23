package app.katari.entry.translation.ui.setup.sheet

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.translate.EntryTranslateRequirement
import app.katari.language.api.name.displayName
import app.katari.model.artifacts.ui.state.formatModelArtifactSize
import app.katari.platform.presentation.platformPresentation
import app.katari.text.recognition.api.preparation.TextRecognitionPreparation
import app.katari.text.recognition.api.preparation.TextRecognitionRequirement
import app.katari.text.recognition.api.preparation.TextRecognitionUnavailableReason
import app.katari.translation.api.engine.TranslationEngineFailure
import app.katari.translation.api.preparation.TranslationPreparation
import app.katari.translation.api.preparation.TranslationRequirement
import app.katari.translation.api.preparation.TranslationSystemSetupReason
import app.katari.translation.api.preparation.TranslationUnavailableReason
import app.katari.translation.ui.presentation.engine.TranslationEngineHelp
import app.katari.translation.ui.presentation.engine.help
import app.katari.translation.ui.presentation.engine.message
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_add
import tachiyomi.i18n.action_change
import tachiyomi.i18n.action_choose
import tachiyomi.i18n.action_download
import tachiyomi.i18n.action_set_up
import tachiyomi.i18n.chapter_translation_engine_needs_user
import tachiyomi.i18n.chapter_translation_engine_required
import tachiyomi.i18n.chapter_translation_page_language
import tachiyomi.i18n.chapter_translation_pipeline_required
import tachiyomi.i18n.chapter_translation_recognition_models
import tachiyomi.i18n.chapter_translation_recognition_unavailable
import tachiyomi.i18n.chapter_translation_setup_in_progress
import tachiyomi.i18n.chapter_translation_target_required
import tachiyomi.i18n.chapter_translation_unsupported_language
import tachiyomi.i18n.reader_text_translation_unsupported_pair_unnamed
import tachiyomi.i18n.translation_engine_language_data
import tachiyomi.i18n.translation_engine_needs_languages
import tachiyomi.i18n.translation_service_disabled
import tachiyomi.i18n.translation_service_missing
import tachiyomi.i18n.translation_settings_unavailable
import tachiyomi.i18n.translation_unsupported_language
import tachiyomi.presentation.core.i18n.stringResource

/** What the sheet says about something missing, and the button that deals with it, if anything can. */
internal class EntryTranslateRequirementRow(
    val title: String,
    val action: Action? = null,
    val subtitle: String? = null,
) {
    class Action(val label: String, val fix: EntryTranslateFix)
}

@Composable
internal fun entryTranslateRequirementRow(requirement: EntryTranslateRequirement): EntryTranslateRequirementRow =
    when (requirement) {
        is EntryTranslateRequirement.Recognition -> recognitionRow(requirement.requirement)
        is EntryTranslateRequirement.Translation -> translationRow(requirement.requirement)
        is EntryTranslateRequirement.EngineNeedsUser -> EntryTranslateRequirementRow(
            stringResource(MR.strings.chapter_translation_engine_needs_user, requirement.engine.engineName),
            action(MR.strings.action_choose, EntryTranslateFix.ChooseEngine),
        )
    }

@Composable
private fun recognitionRow(requirement: TextRecognitionRequirement): EntryTranslateRequirementRow = when (requirement) {
    is TextRecognitionPreparation.LanguageRequired -> EntryTranslateRequirementRow(
        stringResource(MR.strings.chapter_translation_page_language),
        action(MR.strings.action_choose, EntryTranslateFix.ChoosePageLanguage(requirement.supportedLanguages)),
    )
    is TextRecognitionPreparation.PipelineChoiceRequired -> EntryTranslateRequirementRow(
        stringResource(MR.strings.chapter_translation_pipeline_required, requirement.language.displayName()),
        action(MR.strings.action_choose, EntryTranslateFix.ChoosePipeline(requirement.language)),
    )
    is TextRecognitionPreparation.ModelsRequired -> EntryTranslateRequirementRow(
        stringResource(
            MR.strings.chapter_translation_recognition_models,
            formatModelArtifactSize(requirement.models.sumOf { it.sizeBytes }),
        ),
        action(MR.strings.action_download, EntryTranslateFix.DownloadRecognitionModels(requirement.models)),
    )
    is TextRecognitionPreparation.PlatformModelsRequired -> EntryTranslateRequirementRow(
        requirement.description,
        action(MR.strings.action_download, EntryTranslateFix.InstallPlatformModels(requirement)),
    )
    is TextRecognitionPreparation.Unavailable -> EntryTranslateRequirementRow(
        when (val reason = requirement.reason) {
            is TextRecognitionUnavailableReason.UnsupportedLanguage ->
                stringResource(MR.strings.chapter_translation_unsupported_language, reason.language.displayName())
            is TextRecognitionUnavailableReason.ComponentUnavailable ->
                stringResource(MR.strings.chapter_translation_recognition_unavailable, reason.reason)
        },
    )
}

@Composable
private fun translationRow(requirement: TranslationRequirement): EntryTranslateRequirementRow = when (requirement) {
    is TranslationPreparation.ProviderDisclosureRequired -> EntryTranslateRequirementRow(
        requirement.disclosure.title,
        EntryTranslateRequirementRow.Action(
            requirement.disclosure.confirmationLabel,
            EntryTranslateFix.AcceptDisclosure(requirement),
        ),
    )
    is TranslationPreparation.ModelDownloadRequired -> EntryTranslateRequirementRow(
        stringResource(MR.strings.translation_engine_language_data, requirement.presentation.engineName),
        action(MR.strings.action_download, EntryTranslateFix.DownloadTranslationModels(requirement)),
    )
    is TranslationPreparation.SystemSetupRequired -> systemSetupRow(requirement)
    is TranslationPreparation.SetupInProgress -> EntryTranslateRequirementRow(
        stringResource(MR.strings.chapter_translation_setup_in_progress, requirement.presentation.engineName),
    )
    is TranslationPreparation.TargetLanguageRequired -> EntryTranslateRequirementRow(
        stringResource(MR.strings.chapter_translation_target_required),
        action(MR.strings.action_choose, EntryTranslateFix.ChooseTargetLanguage),
    )
    is TranslationPreparation.EngineChoiceRequired -> EntryTranslateRequirementRow(
        stringResource(MR.strings.chapter_translation_engine_required),
        action(MR.strings.action_choose, EntryTranslateFix.ChooseEngine),
    )
    is TranslationPreparation.Unavailable -> unavailableRow(requirement.reason)
}

@Composable
private fun systemSetupRow(requirement: TranslationPreparation.SystemSetupRequired): EntryTranslateRequirementRow {
    val fix = EntryTranslateFix.OpenEngineSetup(requirement.engine)
    return when (val reason = requirement.reason) {
        TranslationSystemSetupReason.ServiceDisabled ->
            EntryTranslateRequirementRow(stringResource(MR.strings.translation_service_disabled), setUp(fix))
        is TranslationSystemSetupReason.LanguageModelsRequired -> {
            val languages = reason.languages.map { it.displayName() }.joinToString(", ")
            EntryTranslateRequirementRow(
                stringResource(
                    MR.strings.translation_engine_needs_languages,
                    requirement.presentation.engineName,
                    languages,
                ),
                action(MR.strings.action_add, fix),
                platformPresentation.addTranslationLanguageHint?.let { stringResource(it, languages) },
            )
        }
        is TranslationSystemSetupReason.ProviderActionRequired ->
            EntryTranslateRequirementRow(reason.description, setUp(fix))
    }
}

@Composable
private fun unavailableRow(reason: TranslationUnavailableReason): EntryTranslateRequirementRow = when (reason) {
    is TranslationUnavailableReason.EngineUnavailable ->
        EntryTranslateRequirementRow(reason.failure.message(), engineHelp(reason.failure))
    is TranslationUnavailableReason.UnsupportedLanguagePair -> EntryTranslateRequirementRow(
        stringResource(
            MR.strings.reader_text_translation_unsupported_pair_unnamed,
            reason.source.displayName(),
            reason.target.displayName(),
        ),
        action(MR.strings.action_change, EntryTranslateFix.ChooseTargetLanguage),
    )
    is TranslationUnavailableReason.UnsupportedLanguage -> EntryTranslateRequirementRow(
        stringResource(MR.strings.translation_unsupported_language, reason.language.displayName()),
        action(MR.strings.action_change, EntryTranslateFix.ChooseTargetLanguage),
    )
    TranslationUnavailableReason.ServiceMissing ->
        EntryTranslateRequirementRow(stringResource(MR.strings.translation_service_missing))
    TranslationUnavailableReason.SystemSettingsUnavailable ->
        EntryTranslateRequirementRow(stringResource(MR.strings.translation_settings_unavailable))
}

@Composable
private fun engineHelp(failure: TranslationEngineFailure): EntryTranslateRequirementRow.Action {
    val help = failure.problem.help
    return action(
        help.label,
        when (help) {
            TranslationEngineHelp.Install,
            TranslationEngineHelp.CheckKey,
            TranslationEngineHelp.SetUp,
            -> EntryTranslateFix.OpenEngineSetup(failure.engine)
            TranslationEngineHelp.Retry -> EntryTranslateFix.TryAgain
        },
    )
}

@Composable
private fun setUp(fix: EntryTranslateFix) = action(MR.strings.action_set_up, fix)

@Composable
private fun action(label: StringResource, fix: EntryTranslateFix) =
    EntryTranslateRequirementRow.Action(stringResource(label), fix)

/** Whether another engine is a way around [this], beside its own fix. */
internal val EntryTranslateRequirement.comesFromEngine: Boolean
    get() = when (this) {
        is EntryTranslateRequirement.Recognition, is EntryTranslateRequirement.EngineNeedsUser -> false
        is EntryTranslateRequirement.Translation ->
            requirement !is TranslationPreparation.EngineChoiceRequired &&
                requirement !is TranslationPreparation.TargetLanguageRequired
    }
