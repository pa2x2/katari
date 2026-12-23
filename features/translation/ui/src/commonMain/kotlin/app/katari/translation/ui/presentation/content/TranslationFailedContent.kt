package app.katari.translation.ui.presentation.content

import androidx.compose.runtime.Composable
import app.katari.translation.api.result.TranslationFailureReason
import app.katari.translation.ui.presentation.TranslationSessionExternalAction
import app.katari.translation.ui.presentation.engine.TranslationEngineHelp
import app.katari.translation.ui.session.TranslationSessionFailure
import app.katari.translation.ui.session.TranslationSessionState
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun FailedContent(
    state: TranslationSessionState.Failed,
    onRetry: () -> Unit,
    onExternalAction: (TranslationSessionExternalAction) -> Unit,
    compact: Boolean,
) {
    val reason = (state.failure as? TranslationSessionFailure.ExecutionFailure)?.execution?.reason
    if (reason is TranslationFailureReason.EngineFailed) {
        EngineFailureContent(reason.failure, onRetry, onExternalAction, compact)
    } else {
        SessionMessage(text = state.message(reason), compact = compact)
        EngineTroubleActions(TranslationEngineHelp.Retry.label, onRetry, onExternalAction)
    }
    DocumentationAction(state.presentation?.documentationUrl, onExternalAction, compact)
}

@Composable
private fun TranslationSessionState.Failed.message(reason: TranslationFailureReason?): String = when (failure) {
    TranslationSessionFailure.PreparationTimedOut,
    TranslationSessionFailure.ExecutionTimedOut,
    -> presentation?.let { stringResource(MR.strings.exception_host_timed_out, it.engineName) }
        ?: stringResource(MR.strings.translation_timed_out)
    TranslationSessionFailure.UnexpectedPreparationFailure,
    TranslationSessionFailure.UnexpectedExecutionFailure,
    is TranslationSessionFailure.ExecutionFailure,
    -> when (reason) {
        TranslationFailureReason.InvalidReadyTranslation -> stringResource(MR.strings.translation_invalid_session)
        is TranslationFailureReason.NoTranslation ->
            stringResource(MR.strings.translation_engine_no_translation, reason.engineName)
        is TranslationFailureReason.EngineFailed, null -> stringResource(MR.strings.translation_failed)
    }
}
