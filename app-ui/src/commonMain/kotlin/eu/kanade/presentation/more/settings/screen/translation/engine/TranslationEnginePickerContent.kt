package eu.kanade.presentation.more.settings.screen.translation.engine

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.translation.api.engine.KnownTranslationEngine
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.engine.TranslationEngineState
import app.katari.translation.ui.picker.engine.TranslationEnginePickerList
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun TranslationEnginePickerContent(
    engines: List<TranslationEngineState>,
    selected: TranslationEngineId?,
    onSelect: (TranslationEngineId) -> Unit,
    onOpenSetup: (TranslationEngineId) -> Unit,
    onOpenDocumentation: (String) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        frame = ScreenFrame.ListDetail,
        topBar = {
            AppBar(
                title = stringResource(MR.strings.translation_settings_engine),
                navigateUp = onBack,
                scrollBehavior = it,
            )
        },
    ) { contentPadding ->
        TranslationEnginePickerList(
            engines = engines,
            selected = selected,
            onSelect = onSelect,
            onOpenSetup = onOpenSetup,
            onOpenDocumentation = onOpenDocumentation,
            showManagementActions = true,
            showMissingSelectionNotice = true,
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        )
    }
}

@Composable
internal fun translationEngineLabel(
    engine: TranslationEngineId,
    engines: List<KnownTranslationEngine>,
): String {
    val known = engines.firstOrNull { it.id == engine }
    return known?.engineName
        ?: stringResource(MR.strings.translation_settings_engine_unknown, engine.value)
}
