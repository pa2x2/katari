package eu.kanade.presentation.more.settings.screen.translation.presentation

import androidx.compose.runtime.Composable
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.more.settings.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The Translation screen's rows. Settings search builds them without values or actions, so both list the same titles
 * and a search hit highlights the row it names. [engineWidget] replaces the engine row's arrow, for an engine that has
 * to be chosen again.
 */
@Composable
internal fun translationSettingsPreferences(
    engine: String? = null,
    engineWidget: (@Composable () -> Unit)? = null,
    target: String? = null,
    seriesLanguages: String? = null,
    onChooseEngine: (() -> Unit)? = null,
    onChooseTarget: (() -> Unit)? = null,
    onOpenSeriesLanguages: (() -> Unit)? = null,
    onChoosePreviewSource: (() -> Unit)? = null,
    previewSource: @Composable () -> Unit = {},
    preview: @Composable () -> Unit = {},
): List<Preference> {
    val hostActions = LocalAppUiGraph.current.translationHostActions
    return listOf(
        Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.translation_settings_engine),
            subtitle = engine,
            storedPreference = hostActions.selectedEngine,
            widget = engineWidget,
            opensPage = engineWidget == null,
            onClick = onChooseEngine,
        ),
        Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.translation_settings_target),
            subtitle = target,
            storedPreference = hostActions.defaultTargetLanguage,
            opensPage = true,
            onClick = onChooseTarget,
        ),
        Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.translation_series_languages),
            subtitle = seriesLanguages,
            isProfileSpecific = true,
            opensPage = true,
            onClick = onOpenSeriesLanguages,
        ),
        Preference.PreferenceGroup(
            title = stringResource(MR.strings.settings_preview),
            preferenceItems = listOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.translation_translate_from),
                    isProfileSpecific = true,
                    widget = previewSource,
                    onClick = onChoosePreviewSource,
                ),
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(MR.strings.translation_settings_preview),
                    isProfileSpecific = true,
                    content = preview,
                ),
            ),
        ),
    )
}
