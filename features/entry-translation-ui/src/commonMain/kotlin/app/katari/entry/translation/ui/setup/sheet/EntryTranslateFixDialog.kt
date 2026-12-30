package app.katari.entry.translation.ui.setup.sheet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.katari.entry.interactions.translate.EntryTranslateRequirement
import app.katari.entry.translation.ui.setup.EntryTranslateSetupController
import app.katari.language.api.name.LanguageName
import app.katari.language.api.name.languageNames
import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.ui.approval.ModelArtifactDownloadApprovalDialog
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.text.recognition.ui.approval.TextRecognitionPlatformModelsDialog
import app.katari.translation.ui.picker.language.TranslationLanguagePickerList
import app.katari.translation.ui.picker.language.translationLanguageOptions
import app.katari.translation.ui.presentation.TranslationPickerSheet
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_allow
import tachiyomi.i18n.chapter_translation_target_required
import tachiyomi.i18n.models_read_text_for_translation
import tachiyomi.i18n.text_recognition_language_required
import tachiyomi.i18n.translation_engine_consent_title
import tachiyomi.presentation.core.i18n.stringResource

/** [fix] as it was started for [requirement] of the chapters of [entries]. */
internal class PendingFix(
    val entries: List<Entry>,
    val requirement: EntryTranslateRequirement,
    val fix: EntryTranslateFix.InDialog,
)

/** Shows the dialog or picker [pending] needs, then calls [onDone]. */
@Composable
internal fun EntryTranslateFixDialog(
    pending: PendingFix,
    controller: EntryTranslateSetupController,
    onDone: () -> Unit,
) {
    when (val fix = pending.fix) {
        is EntryTranslateFix.ChoosePageLanguage -> LanguagePicker(
            title = stringResource(MR.strings.text_recognition_language_required),
            options = remember(fix) { languageNames(fix.languages) },
            onSelect = { controller.choosePageLanguage(pending.entries, it) },
            onDone = onDone,
        )
        EntryTranslateFix.ChooseTargetLanguage -> LanguagePicker(
            title = stringResource(MR.strings.chapter_translation_target_required),
            options = remember { translationLanguageOptions() },
            onSelect = { controller.chooseTargetLanguage(pending.entries, it) },
            onDone = onDone,
        )
        EntryTranslateFix.ChooseEngine -> EntryTranslateEnginePicker(controller, onDone)
        is EntryTranslateFix.DownloadRecognitionModels -> ModelArtifactDownloadApprovalDialog(
            artifacts = fix.models,
            purpose = MR.strings.models_read_text_for_translation,
            onApprove = {
                controller.downloadRecognitionModels(pending.requirement, it)
                onDone()
            },
            onDismiss = onDone,
        )
        is EntryTranslateFix.InstallPlatformModels -> TextRecognitionPlatformModelsDialog(
            description = fix.models.description,
            approximateSizeBytes = fix.models.approximateSizeBytes,
            onApprove = {
                controller.installPlatformModels(pending.requirement, fix.models)
                onDone()
            },
            onDismiss = onDone,
        )
        is EntryTranslateFix.AcceptDisclosure -> ConfirmDialog(
            title = stringResource(
                MR.strings.translation_engine_consent_title,
                fix.disclosure.presentation.engineName,
            ),
            text = stringResource(fix.disclosure.disclosure.message),
            confirmLabel = stringResource(MR.strings.action_allow),
            onConfirm = {
                controller.acceptDisclosure(pending.requirement, fix.disclosure)
                onDone()
            },
            onDismissRequest = onDone,
        )
    }
}

@Composable
private fun LanguagePicker(
    title: String,
    options: List<LanguageName>,
    onSelect: (LanguageTag) -> Unit,
    onDone: () -> Unit,
) {
    TranslationPickerSheet(title = title, onDismiss = onDone) {
        TranslationLanguagePickerList(
            options = options,
            selected = null,
            onSelect = {
                onSelect(it)
                onDone()
            },
        )
    }
}
