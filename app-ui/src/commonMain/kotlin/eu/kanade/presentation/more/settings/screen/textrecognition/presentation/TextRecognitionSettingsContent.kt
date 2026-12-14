package eu.kanade.presentation.more.settings.screen.textrecognition.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.model.artifacts.ui.state.formatModelArtifactSize
import app.katari.model.compute.ui.ModelComputeDialog
import app.katari.model.compute.ui.ModelComputeViewModel
import app.katari.model.compute.ui.modelComputeSummary
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.text.recognition.api.host.TextRecognitionHostActions
import app.katari.text.recognition.ui.models.TextRecognitionStoredModels
import app.katari.text.recognition.ui.settings.TextRecognitionPlaygroundState
import app.katari.text.recognition.ui.settings.TextRecognitionSettingsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.GuideButton
import eu.kanade.presentation.more.settings.PreferenceScreen
import eu.kanade.presentation.more.settings.widget.draft.SettingsDraftSaveBar
import eu.kanade.presentation.more.settings.widget.draft.rememberSettingsDraftLeaveGuard
import kotlinx.coroutines.flow.Flow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun TextRecognitionSettingsContent(
    state: TextRecognitionSettingsState,
    hostActions: TextRecognitionHostActions,
    storedModels: TextRecognitionStoredModels?,
    onBack: (() -> Unit)?,
    onChooseEngine: () -> Unit,
    onChooseLanguages: () -> Unit,
    onOpenModels: () -> Unit,
    onChoosePlaygroundLanguage: () -> Unit,
    onChooseImage: () -> Unit,
    onApprovePlaygroundModels: (List<ModelArtifactDownloadApproval>) -> Unit,
    onApprovePlaygroundPlatformModels: (TextRecognitionPlaygroundState.PlatformModelsRequired) -> Unit,
    observeModels: (List<ModelArtifactDescriptor>) -> Flow<Map<ModelArtifactDescriptor, ModelArtifactState>>,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    compute: ModelComputeViewModel = metroViewModel(),
) {
    val computeStatus by compute.status.collectAsState()
    var choosingCompute by rememberSaveable { mutableStateOf(false) }
    if (choosingCompute) ModelComputeDialog(onDismissRequest = { choosingCompute = false }, model = compute)
    val navigateUp = rememberSettingsDraftLeaveGuard(
        hasUnsavedChanges = state.hasUnsavedProfileChanges,
        saveEnabled = state.hasUnsavedProfileChanges,
        onSave = onSave,
        onDiscard = onDiscard,
        onLeave = onBack,
    )

    Scaffold(
        topBar = {
            AppBar(
                title = stringResource(MR.strings.text_recognition_title),
                navigateUp = onBack?.let { navigateUp },
                actions = { GuideButton(page = "translation/#text-recognition") },
            )
        },
        bottomBar = {
            SettingsDraftSaveBar(
                visible = state.hasUnsavedProfileChanges,
                saveEnabled = state.hasUnsavedProfileChanges,
                onDiscard = onDiscard,
                onSave = onSave,
            )
        },
    ) { contentPadding ->
        PreferenceScreen(
            items = textRecognitionSettingsPreferences(
                engine = state.effectiveProvider?.name
                    ?: stringResource(MR.strings.text_recognition_engine_status_not_included),
                languages = if (state.draft.overrides.isEmpty()) {
                    stringResource(MR.strings.text_recognition_settings_languages_default)
                } else {
                    pluralStringResource(
                        MR.plurals.text_recognition_settings_languages_choices,
                        state.draft.overrides.size,
                        state.draft.overrides.size,
                    )
                },
                compute = computeStatus?.let { modelComputeSummary(it) },
                storage = storedModels?.let {
                    storageSummary(it)
                } ?: stringResource(MR.strings.model_artifacts_summary),
                onChooseEngine = onChooseEngine,
                onChooseLanguages = onChooseLanguages,
                onChooseCompute = { choosingCompute = true },
                onOpenModels = onOpenModels,
                playground = {
                    TextRecognitionPlayground(
                        state = state,
                        hostActions = hostActions,
                        onChooseLanguage = onChoosePlaygroundLanguage,
                        onChooseImage = onChooseImage,
                        onApproveModels = onApprovePlaygroundModels,
                        onApprovePlatformModels = onApprovePlaygroundPlatformModels,
                        observeModels = observeModels,
                    )
                },
            ),
            contentPadding = contentPadding,
        )
    }
}

/** Total model storage, and how much of it no engine in this build needs. */
@Composable
private fun storageSummary(models: TextRecognitionStoredModels): String {
    val total = formatModelArtifactSize(models.totalBytes)
    return if (models.obsoleteBytes > 0) {
        stringResource(
            MR.strings.text_recognition_models_storage_summary,
            total,
            formatModelArtifactSize(models.obsoleteBytes),
        )
    } else {
        total
    }
}
