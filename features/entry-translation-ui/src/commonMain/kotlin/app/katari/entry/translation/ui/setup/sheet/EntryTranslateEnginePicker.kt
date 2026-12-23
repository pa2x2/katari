package app.katari.entry.translation.ui.setup.sheet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.katari.entry.translation.ui.setup.EntryTranslateSetupController
import app.katari.translation.api.engine.TranslationEngineInspection
import app.katari.translation.ui.picker.engine.TranslationEnginePickerList
import app.katari.translation.ui.presentation.TranslationPickerSheet
import tachiyomi.i18n.MR
import tachiyomi.i18n.translation_choose_engine
import tachiyomi.presentation.core.i18n.stringResource

/** Every translation engine there is, to use one that is ready or to set another up, for the whole profile. */
@Composable
internal fun EntryTranslateEnginePicker(controller: EntryTranslateSetupController, onDone: () -> Unit) {
    var inspection by remember { mutableStateOf<TranslationEngineInspection?>(null) }
    var visits by remember { mutableIntStateOf(0) }
    val uriHandler = LocalUriHandler.current
    // An engine may have been set up since the engines were last looked at
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { visits++ }
    LaunchedEffect(visits) { controller.inspectEngines().collect { inspection = it } }
    TranslationPickerSheet(title = stringResource(MR.strings.translation_choose_engine), onDismiss = onDone) {
        TranslationEnginePickerList(
            engines = inspection?.engines.orEmpty(),
            selected = inspection?.selectedEngine,
            onSelect = {
                controller.chooseEngine(it)
                onDone()
            },
            modifier = Modifier.weight(1f, fill = false),
            onOpenSetup = controller::openEngineSetup,
            onOpenDocumentation = uriHandler::openUri,
        )
    }
}
