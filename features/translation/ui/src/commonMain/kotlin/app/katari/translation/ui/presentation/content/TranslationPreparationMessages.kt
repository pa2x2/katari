package app.katari.translation.ui.presentation.content

import androidx.compose.runtime.Composable
import app.katari.language.api.name.displayName
import app.katari.translation.api.preparation.TranslationRejectionReason
import app.katari.translation.api.preparation.TranslationSystemSetupReason
import app.katari.translation.api.preparation.TranslationUnavailableReason
import app.katari.translation.ui.presentation.engine.message
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun TranslationSystemSetupReason.message(): String {
    return when (this) {
        TranslationSystemSetupReason.ServiceDisabled ->
            stringResource(MR.strings.translation_service_disabled)
        is TranslationSystemSetupReason.LanguageModelsRequired ->
            stringResource(MR.strings.translation_system_setup_required)
        is TranslationSystemSetupReason.ProviderActionRequired -> description
    }
}

@Composable
internal fun TranslationUnavailableReason.message(): String {
    return when (this) {
        TranslationUnavailableReason.ServiceMissing ->
            stringResource(MR.strings.translation_service_missing)
        TranslationUnavailableReason.SystemSettingsUnavailable ->
            stringResource(MR.strings.translation_settings_unavailable)
        is TranslationUnavailableReason.UnsupportedLanguage ->
            stringResource(MR.strings.translation_unsupported_language, language.displayName())
        is TranslationUnavailableReason.UnsupportedLanguagePair ->
            stringResource(
                MR.strings.translation_unsupported_pair,
                source.displayName(),
                target.displayName(),
            )
        is TranslationUnavailableReason.EngineUnavailable ->
            failure.message()
    }
}

@Composable
internal fun TranslationRejectionReason.message(): String {
    return when (this) {
        TranslationRejectionReason.BlankInput -> stringResource(MR.strings.translation_blank_input)
        is TranslationRejectionReason.InputTooLarge -> stringResource(
            MR.strings.translation_input_too_large,
            actualCodePoints,
            maximumCodePoints,
        )
    }
}
