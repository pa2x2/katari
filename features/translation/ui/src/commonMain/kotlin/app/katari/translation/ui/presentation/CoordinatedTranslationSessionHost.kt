package app.katari.translation.ui.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import app.katari.core.platform.clipboard.TextClipboard
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.translation.api.host.TranslationHostActionResult
import app.katari.translation.api.host.TranslationSetupDestination
import app.katari.translation.ui.presentation.language.TranslationKeptTargetSnackbar
import app.katari.translation.ui.session.TranslationSessionHostCoordinator
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The translation popup and its pickers for a reader.
 *
 * [openLink] opens the documentation links the popup offers, through the app's link opener; [clipboard] takes the
 * translation the popup copies.
 * [snackbarHostState] announces languages the content starts keeping; without it they are kept silently.
 * [onChooseSourceLanguage] replaces the source picker, for readers that own the language their text was read in.
 */
@Composable
fun CoordinatedTranslationSessionHost(
    coordinator: TranslationSessionHostCoordinator,
    openLink: (String) -> Unit,
    clipboard: TextClipboard,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = coordinator.controller::dismiss,
    onPopupBoundsChanged: (Rect?) -> Unit = {},
    popupAvoids: Rect? = null,
    speechState: TranslationResultSpeechState = TranslationResultSpeechState(),
    onSpeechToggle: ((TranslationResultSpeechTarget) -> Unit)? = null,
    snackbarHostState: SnackbarHostState? = null,
    onChooseSourceLanguage: (() -> Unit)? = null,
) {
    val messages = rememberScreenMessages()
    val picker by coordinator.picker.collectAsState()
    val languageSuggestions by coordinator.languageSuggestions.collectAsState()
    var latestResult by remember(coordinator) { mutableStateOf<TranslationHostActionResult?>(null) }

    TranslationSessionHost(
        controller = coordinator.controller,
        clipboard = clipboard,
        onExternalAction = { action ->
            if (action == TranslationSessionExternalAction.ChooseSourceLanguage && onChooseSourceLanguage != null) {
                onChooseSourceLanguage()
            } else {
                coordinator.handleExternalAction(action, openLink)
            }
        },
        modifier = modifier,
        onDismiss = onDismiss,
        onPopupBoundsChanged = onPopupBoundsChanged,
        popupAvoids = popupAvoids,
        speechState = speechState,
        onSpeechToggle = onSpeechToggle,
        onSelectSource = coordinator::selectSuggestedSource,
        onSelectTarget = coordinator::selectSuggestedTarget,
        onSelectEngine = coordinator::selectOfferedEngine,
        languageSuggestions = languageSuggestions,
    )
    snackbarHostState?.let { TranslationKeptTargetSnackbar(coordinator, it) }
    LaunchedEffect(coordinator) {
        coordinator.results.collect { result ->
            latestResult = result
        }
    }
    val resultMessage = when (val result = latestResult) {
        null,
        TranslationHostActionResult.Completed,
        -> null
        TranslationHostActionResult.ModelsReady ->
            stringResource(MR.strings.translation_settings_models_ready)
        is TranslationHostActionResult.ModelsFailed -> result.reason
        is TranslationHostActionResult.SetupOpened ->
            when (result.destination) {
                TranslationSetupDestination.InApp -> null
                TranslationSetupDestination.External ->
                    stringResource(MR.strings.translation_settings_external_setup_opened)
            }
        TranslationHostActionResult.SetupUnsupported ->
            stringResource(MR.strings.translation_settings_setup_unsupported)
        TranslationHostActionResult.ServiceMissing ->
            stringResource(MR.strings.translation_service_missing)
        TranslationHostActionResult.SettingsUnavailable ->
            stringResource(MR.strings.translation_settings_unavailable)
        is TranslationHostActionResult.Failed -> result.reason
    }
    LaunchedEffect(resultMessage) {
        resultMessage?.let { messages.show(it, long = true) }
    }
    picker?.let { selectedPicker ->
        TranslationSessionPickerSheet(
            coordinator = coordinator,
            picker = selectedPicker,
            openLink = openLink,
        )
    }
}
