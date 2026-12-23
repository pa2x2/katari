package app.katari.entry.interactions.book.reader.translation

import app.katari.entry.interactions.book.processor.BookReaderProcessorRegistry
import app.katari.entry.viewer.settings.shared.ReaderSettingsSection
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingAction
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingAvailability
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingText
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingsProvider
import app.katari.entry.viewer.settings.shared.ReaderSharedTogglePreferenceBinding
import app.katari.entry.viewer.settings.shared.ReaderSharedToggleSetting
import app.katari.entry.viewer.settings.shared.StandardReaderCapabilities
import app.katari.translation.api.availability.TranslationDeviceAvailability
import app.katari.translation.api.host.TranslationHostActions
import app.katari.translation.api.host.TranslationSettingsDestination
import app.katari.translation.ui.presentation.engine.message
import dev.icerock.moko.resources.StringResource
import kotlinx.coroutines.flow.map
import tachiyomi.i18n.MR
import tachiyomi.i18n.book_reader_automatic_translation
import tachiyomi.i18n.book_reader_automatic_translation_summary
import tachiyomi.i18n.book_reader_configure_translation
import tachiyomi.i18n.book_reader_translation_engine_missing
import tachiyomi.i18n.book_reader_translation_engine_not_configured
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.translation_engine_not_set_up
import tachiyomi.i18n.translation_service_missing

internal class BookAutomaticTranslationSettingsProvider(
    processorRegistry: BookReaderProcessorRegistry,
    private val preferences: BookAutomaticTranslationPreferences,
    private val translationHostActions: TranslationHostActions,
    private val translationSettings: TranslationSettingsDestination,
) : ReaderSharedSettingsProvider {
    override val potentialCapabilities = processorRegistry.potentialReaderCapabilities()
    override val potentialCapabilitiesBySettingsSurface =
        processorRegistry.potentialReaderCapabilitiesBySettingsSurface()
    private val automaticSelectionPreferences = potentialCapabilitiesBySettingsSurface.keys.associateWith(
        preferences::automaticSelectionEnabled,
    )

    val automaticSelection = ReaderSharedToggleSetting(
        id = BookAutomaticTranslationPreferences.AUTOMATIC_SELECTION_SETTING_ID,
        title = ReaderSharedSettingText { context ->
            context.stringResource(MR.strings.book_reader_automatic_translation)
        },
        summary = ReaderSharedSettingText { context ->
            context.stringResource(MR.strings.book_reader_automatic_translation_summary)
        },
        section = ReaderSettingsSection.Translation,
        preferenceBinding = ReaderSharedTogglePreferenceBinding.PerSettingsSurface(
            automaticSelectionPreferences,
        ),
        requiredCapabilities = setOf(
            StandardReaderCapabilities.StableTextSelection,
            StandardReaderCapabilities.SelectionAnchoring,
        ),
        availabilityChanges = translationHostActions.selectedEngine.changes().map { Unit },
        resolveAvailability = {
            translationHostActions.deviceAvailability().toReaderAvailability()
        },
    )

    override val settings = listOf(automaticSelection)

    fun automaticSelectionEnabled(settingsSurfaceId: String) =
        requireNotNull(automaticSelectionPreferences[settingsSurfaceId]) {
            "No automatic translation preference is registered for viewer settings surface '$settingsSurfaceId'"
        }

    private fun TranslationDeviceAvailability.toReaderAvailability(): ReaderSharedSettingAvailability {
        return when (this) {
            TranslationDeviceAvailability.Available -> ReaderSharedSettingAvailability.Available
            TranslationDeviceAvailability.EngineNotConfigured ->
                disabled(MR.strings.book_reader_translation_engine_not_configured)
            is TranslationDeviceAvailability.SelectedEngineMissing ->
                disabled(MR.strings.book_reader_translation_engine_missing, engine.value)
            is TranslationDeviceAvailability.SelectedEngineNeedsSetup ->
                disabled(MR.strings.translation_engine_not_set_up, engineName)
            is TranslationDeviceAvailability.SelectedEngineUnavailable ->
                disabled(ReaderSharedSettingText(failure::message))
            TranslationDeviceAvailability.TranslationServiceMissing ->
                disabled(MR.strings.translation_service_missing)
        }
    }

    private fun disabled(resource: StringResource, vararg arguments: Any): ReaderSharedSettingAvailability.Disabled =
        disabled(ReaderSharedSettingText { context -> context.stringResource(resource, *arguments) })

    private fun disabled(reason: ReaderSharedSettingText): ReaderSharedSettingAvailability.Disabled {
        return ReaderSharedSettingAvailability.Disabled(
            reason = reason,
            action = ReaderSharedSettingAction(
                label = ReaderSharedSettingText { context ->
                    context.stringResource(MR.strings.book_reader_configure_translation)
                },
                perform = translationSettings::openTranslationSettings,
            ),
        )
    }
}
