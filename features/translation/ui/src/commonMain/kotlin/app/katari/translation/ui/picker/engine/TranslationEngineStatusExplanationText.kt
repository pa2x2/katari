package app.katari.translation.ui.picker.engine

import androidx.compose.runtime.Composable
import app.katari.translation.api.preparation.TranslationSystemSetupReason
import app.katari.translation.ui.presentation.content.message
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun TranslationEngineStatusExplanation.text(): String {
    return when (this) {
        TranslationEngineStatusExplanation.InstallProvider ->
            stringResource(MR.strings.translation_engine_install_explanation)
        TranslationEngineStatusExplanation.ProviderDisclosure ->
            stringResource(MR.strings.translation_engine_consent_explanation)
        TranslationEngineStatusExplanation.LanguageData ->
            stringResource(MR.strings.translation_models_required)
        is TranslationEngineStatusExplanation.ProviderText -> stringResource(text)
        is TranslationEngineStatusExplanation.SystemSetup -> reason.text()
        is TranslationEngineStatusExplanation.Unavailable -> {
            buildReason?.let { stringResource(it) } ?: reason.message()
        }
    }
}

@Composable
private fun TranslationSystemSetupReason.text(): String {
    return when (this) {
        TranslationSystemSetupReason.ServiceDisabled ->
            stringResource(MR.strings.translation_service_disabled)
        is TranslationSystemSetupReason.LanguageModelsRequired ->
            stringResource(MR.strings.translation_models_required)
        is TranslationSystemSetupReason.ProviderActionRequired -> stringResource(description)
    }
}
