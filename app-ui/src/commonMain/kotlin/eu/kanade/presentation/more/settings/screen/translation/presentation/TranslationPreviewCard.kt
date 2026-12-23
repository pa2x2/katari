package eu.kanade.presentation.more.settings.screen.translation.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.list.ControlRow
import app.katari.translation.ui.presentation.TranslationResultSpeechState
import app.katari.translation.ui.presentation.TranslationSessionExternalAction
import app.katari.translation.ui.presentation.TranslationWorkbench
import app.katari.translation.ui.session.TranslationSessionController
import eu.kanade.presentation.more.settings.widget.preferenceHighlight

/** Translates [text] for real with the profile's engine and language, and offers what is missing for that. */
@Composable
internal fun TranslationPreviewCard(
    text: String,
    controller: TranslationSessionController,
    onTextChange: (String) -> Unit,
    onExternalAction: (TranslationSessionExternalAction) -> Unit,
) {
    val session by controller.state.collectAsState()
    ControlRow(modifier = Modifier.preferenceHighlight()) {
        TranslationWorkbench(
            text = text,
            session = session,
            sourceSpeechTarget = null,
            speechState = TranslationResultSpeechState(),
            onTextChange = onTextChange,
            onClear = { onTextChange("") },
            onSpeechToggle = null,
            onExecute = controller::execute,
            onRetry = controller::retry,
            onSelectSource = controller::selectSourceLanguage,
            onSelectEngine = controller::selectEngine,
            onExternalAction = onExternalAction,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
