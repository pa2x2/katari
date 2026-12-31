package eu.kanade.presentation.more.settings.screen.translation

import app.katari.presentation.kit.feedback.ScreenMessages
import app.katari.translation.api.host.TranslationHostActionResult
import app.katari.translation.api.host.TranslationSetupDestination
import tachiyomi.i18n.*

internal fun ScreenMessages.presentTranslationHostActionResult(result: TranslationHostActionResult) {
    when (result) {
        TranslationHostActionResult.Completed -> Unit
        TranslationHostActionResult.ModelsReady -> show(MR.strings.translation_settings_models_ready)
        is TranslationHostActionResult.SetupOpened ->
            if (result.destination == TranslationSetupDestination.External) {
                show(MR.strings.translation_settings_external_setup_opened)
            }
        TranslationHostActionResult.SetupUnsupported -> show(MR.strings.translation_settings_setup_unsupported)
        TranslationHostActionResult.ServiceMissing,
        TranslationHostActionResult.SettingsUnavailable,
        -> show(MR.strings.translation_service_missing)
        TranslationHostActionResult.Failed -> show(MR.strings.translation_settings_setup_failed)
    }
}
