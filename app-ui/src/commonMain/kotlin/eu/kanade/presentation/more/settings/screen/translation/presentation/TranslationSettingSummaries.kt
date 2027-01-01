package eu.kanade.presentation.more.settings.screen.translation.presentation

import androidx.compose.runtime.Composable
import app.katari.language.api.name.displayName
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import eu.kanade.presentation.more.settings.screen.translation.state.TranslationEngineChoice
import eu.kanade.presentation.more.settings.screen.translation.state.TranslationPreviewState
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun engineSummary(engine: TranslationEngineChoice): String = when (engine) {
    TranslationEngineChoice.Checking -> stringResource(MR.strings.engine_status_checking)
    TranslationEngineChoice.None -> stringResource(MR.strings.translation_choose_engine)
    is TranslationEngineChoice.Here -> engine.engine.engineName
    is TranslationEngineChoice.NotHere -> joinToLine(engine.engineName, stringResource(MR.strings.not_on_this_device))
}

@Composable
internal fun targetSummary(preview: TranslationPreviewState): String {
    val language = preview.targetLanguage.displayName()
    return if (preview.targetFollowsApp) {
        joinToLine(
            stringResource(MR.strings.pref_app_language),
            language,
        )
    } else {
        language
    }
}

/** How many series use languages of their own, null while [count] loads. */
@Composable
internal fun seriesLanguagesSummary(count: Int?): String? = when (count) {
    null -> null
    0 -> stringResource(MR.strings.translation_series_languages_none)
    else -> pluralStringResource(MR.plurals.translation_series_languages_count, count, count)
}

@Composable
internal fun ChooseEngineButton(onClick: () -> Unit) {
    Button(label = stringResource(MR.strings.action_choose), onClick = onClick, style = ButtonStyle.Tonal)
}
