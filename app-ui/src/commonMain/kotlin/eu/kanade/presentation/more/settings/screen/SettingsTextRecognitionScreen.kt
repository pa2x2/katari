package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.files.DocumentPickerRequest
import app.katari.presentation.kit.files.rememberDocumentPicker
import app.katari.ui.di.AppUiGraph
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.textrecognition.TextRecognitionSettingsViewModel
import eu.kanade.presentation.more.settings.screen.textrecognition.engine.TextRecognitionEnginePickerScreen
import eu.kanade.presentation.more.settings.screen.textrecognition.language.TextRecognitionPlaygroundLanguageScreen
import eu.kanade.presentation.more.settings.screen.textrecognition.languages.TextRecognitionLanguagesScreen
import eu.kanade.presentation.more.settings.screen.textrecognition.models.ModelArtifactStorageScreen
import eu.kanade.presentation.more.settings.screen.textrecognition.presentation.TextRecognitionSettingsContent
import eu.kanade.presentation.more.settings.screen.textrecognition.presentation.textRecognitionSettingsPreferences
import eu.kanade.presentation.util.LocalBackPress
import eu.kanade.tachiyomi.ui.base.viewmodel.rememberPageViewModel
import tachiyomi.i18n.*

class SettingsTextRecognitionScreen : SearchableSettings() {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.text_recognition_title

    @Composable
    override fun getPreferences(): List<Preference> = textRecognitionSettingsPreferences()

    override fun isOffered(graph: AppUiGraph): Boolean = graph.textRecognitionHostActions.providers.isNotEmpty()

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val backPress = LocalBackPress.current
        val model = rememberTextRecognitionSettingsViewModel()
        val state by model.state.collectAsState()
        val storedModels by model.storedModels.collectAsState()
        val messages = rememberScreenMessages()
        val pickImage = rememberDocumentPicker(DocumentPickerRequest.PickImage) { pick ->
            pick?.let { model.tryImage(it.uri) }
        }

        TextRecognitionSettingsContent(
            state = state,
            hostActions = model.hostActions,
            storedModels = storedModels,
            onBack = backPress?.let { { it.invoke() } },
            onChooseEngine = { navigator.push(TextRecognitionEnginePickerScreen()) },
            onChooseLanguages = { navigator.push(TextRecognitionLanguagesScreen()) },
            onOpenModels = { navigator.push(ModelArtifactStorageScreen()) },
            onChoosePlaygroundLanguage = { navigator.push(TextRecognitionPlaygroundLanguageScreen()) },
            onChooseImage = {
                if (!pickImage.launch()) messages.show(MR.strings.file_picker_error)
            },
            onApprovePlaygroundModels = model.controller::approvePlaygroundModels,
            onApprovePlaygroundPlatformModels = model.controller::approvePlaygroundPlatformModels,
            observeModels = model.controller::observeModels,
            onSave = model.controller::save,
            onDiscard = model.controller::discard,
        )
    }
}

@Composable
internal fun Screen.rememberTextRecognitionSettingsViewModel(): TextRecognitionSettingsViewModel =
    rememberPageViewModel<SettingsTextRecognitionScreen, TextRecognitionSettingsViewModel>()
