package eu.kanade.presentation.more.settings.screen.tts

import app.katari.presentation.kit.feedback.ScreenMessages
import app.katari.tts.api.host.TtsHostActionResult
import app.katari.tts.api.host.TtsSetupDestination
import tachiyomi.i18n.*

internal fun ScreenMessages.presentTtsHostActionResult(result: TtsHostActionResult) {
    when (result) {
        TtsHostActionResult.Completed -> Unit
        is TtsHostActionResult.SetupOpened -> if (result.destination == TtsSetupDestination.External) {
            show(MR.strings.tts_settings_external_setup_opened)
        }
        TtsHostActionResult.SetupUnsupported,
        TtsHostActionResult.ServiceMissing,
        TtsHostActionResult.SettingsUnavailable,
        -> show(MR.strings.tts_settings_setup_unavailable)
        TtsHostActionResult.Failed -> show(MR.strings.tts_settings_setup_failed)
    }
}
