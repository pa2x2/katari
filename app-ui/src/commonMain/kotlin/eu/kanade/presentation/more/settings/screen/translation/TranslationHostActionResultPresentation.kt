package eu.kanade.presentation.more.settings.screen.translation

import app.katari.core.platform.PlatformContext
import app.katari.presentation.kit.feedback.ScreenMessages
import app.katari.translation.api.host.TranslationHostActionResult
import app.katari.translation.api.host.TranslationSetupDestination
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource

internal fun ScreenMessages.presentTranslationHostActionResult(
    context: PlatformContext,
    result: TranslationHostActionResult,
) {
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
        is TranslationHostActionResult.ModelsFailed -> showSetupFailed(context, result.reason)
        is TranslationHostActionResult.Failed -> showSetupFailed(context, result.reason)
    }
}

private fun ScreenMessages.showSetupFailed(context: PlatformContext, reason: String) {
    show(context.stringResource(MR.strings.translation_settings_setup_failed, reason))
}
