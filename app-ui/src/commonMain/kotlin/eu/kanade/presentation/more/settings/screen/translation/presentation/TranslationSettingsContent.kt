package eu.kanade.presentation.more.settings.screen.translation.presentation

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.ArrowDropDown
import app.katari.language.api.name.displayName
import app.katari.presentation.kit.chip.AssistChip
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarTitle
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.translation.ui.presentation.TranslationSessionExternalAction
import app.katari.translation.ui.session.TranslationSessionController
import eu.kanade.presentation.components.GuideButton
import eu.kanade.presentation.more.settings.PreferenceScreen
import eu.kanade.presentation.more.settings.screen.translation.state.TranslationEngineChoice
import eu.kanade.presentation.more.settings.screen.translation.state.TranslationPreviewState
import eu.kanade.presentation.more.settings.widget.ProfileSpecificChip
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The choices translation uses everywhere, each counting at once, above a try-out that translates with them. */
@Composable
internal fun TranslationSettingsContent(
    preview: TranslationPreviewState,
    seriesLanguageCount: Int?,
    controller: TranslationSessionController,
    onBack: (() -> Unit)?,
    onChooseEngine: () -> Unit,
    onChooseTarget: () -> Unit,
    onOpenSeriesLanguages: () -> Unit,
    onChooseSource: () -> Unit,
    onTextChange: (String) -> Unit,
    onExternalAction: (TranslationSessionExternalAction) -> Unit,
) {
    Scaffold(
        topBar = {
            AppBar(
                titleContent = {
                    AppBarTitle(
                        title = stringResource(MR.strings.translation_title),
                        titleSuffix = { ProfileSpecificChip() },
                    )
                },
                navigateUp = onBack,
                actions = { GuideButton(page = "translation/") },
            )
        },
    ) { contentPadding ->
        PreferenceScreen(
            items = translationSettingsPreferences(
                engine = engineSummary(preview.engine),
                engineWidget = if (preview.engine is TranslationEngineChoice.NotHere) {
                    { ChooseEngineButton(onChooseEngine) }
                } else {
                    null
                },
                target = targetSummary(preview),
                seriesLanguages = seriesLanguagesSummary(seriesLanguageCount),
                onChooseEngine = onChooseEngine,
                onChooseTarget = onChooseTarget,
                onOpenSeriesLanguages = onOpenSeriesLanguages,
                onChoosePreviewSource = onChooseSource,
                previewSource = {
                    AssistChip(
                        label = preview.sourceLanguage.displayName(),
                        onClick = onChooseSource,
                        trailingIcon = MaterialSymbols.Rounded.ArrowDropDown,
                    )
                },
                preview = { TranslationPreviewCard(preview.text, controller, onTextChange, onExternalAction) },
            ),
            contentPadding = contentPadding,
        )
    }
}
