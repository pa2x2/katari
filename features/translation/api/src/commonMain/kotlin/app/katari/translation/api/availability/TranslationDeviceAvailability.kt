package app.katari.translation.api.availability

import app.katari.translation.api.engine.TranslationEngineFailure
import app.katari.translation.api.engine.TranslationEngineId

/**
 * Request-independent availability of the profile-selected Translation engine.
 *
 * Language detection, language-pair support, and model readiness are intentionally excluded. They can only be
 * inspected authoritatively after a real [app.katari.translation.api.request.TranslationRequest] exists.
 */
sealed interface TranslationDeviceAvailability {
    data object Available : TranslationDeviceAvailability

    data object EngineNotConfigured : TranslationDeviceAvailability

    data class SelectedEngineMissing(
        val engine: TranslationEngineId,
    ) : TranslationDeviceAvailability

    data class SelectedEngineNeedsSetup(
        val engineName: String,
    ) : TranslationDeviceAvailability

    data class SelectedEngineUnavailable(
        val failure: TranslationEngineFailure,
    ) : TranslationDeviceAvailability

    data object TranslationServiceMissing : TranslationDeviceAvailability
}
