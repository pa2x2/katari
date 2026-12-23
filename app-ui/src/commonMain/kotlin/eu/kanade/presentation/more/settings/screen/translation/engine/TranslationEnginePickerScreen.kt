package eu.kanade.presentation.more.settings.screen.translation.engine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.screen.rememberTranslationSettingsViewModel
import eu.kanade.presentation.more.settings.screen.translation.presentTranslationHostActionResult
import eu.kanade.presentation.more.settings.screen.translation.state.id
import eu.kanade.presentation.util.Screen

internal class TranslationEnginePickerScreen : Screen() {

    @Composable
    override fun Content() {
        val context = currentPlatformContext()
        val linkOpener = LocalAppUiGraph.current.linkOpener
        val messages = rememberScreenMessages()
        val navigator = LocalNavigator.currentOrThrow
        val model = rememberTranslationSettingsViewModel()
        val preview by model.preview.collectAsState()
        val engines by model.engines.collectAsState()

        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.onResume() }
        TranslationEnginePickerContent(
            engines = engines,
            selected = preview.engine.id,
            onSelect = { engine ->
                model.setEngine(engine)
                navigator.pop()
            },
            onOpenSetup = { engine ->
                model.openSetup(engine) { messages.presentTranslationHostActionResult(context, it) }
            },
            onOpenDocumentation = { linkOpener.open(context, it, forceDefaultBrowser = true) },
            onBack = navigator::pop,
        )
    }
}
