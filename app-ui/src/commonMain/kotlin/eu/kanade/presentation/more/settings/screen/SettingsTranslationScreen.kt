package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.translation.api.host.TranslationHostActionResult
import app.katari.translation.ui.presentation.TranslationSessionExternalAction
import app.katari.ui.di.AppUiGraph
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.translation.TranslationSettingsViewModel
import eu.kanade.presentation.more.settings.screen.translation.engine.TranslationEnginePickerScreen
import eu.kanade.presentation.more.settings.screen.translation.language.TranslationLanguagePickerScreen
import eu.kanade.presentation.more.settings.screen.translation.language.TranslationLanguagePickerTarget
import eu.kanade.presentation.more.settings.screen.translation.presentTranslationHostActionResult
import eu.kanade.presentation.more.settings.screen.translation.presentation.TranslationSettingsContent
import eu.kanade.presentation.more.settings.screen.translation.presentation.translationSettingsPreferences
import eu.kanade.presentation.more.settings.screen.translation.series.SeriesTranslationLanguagesScreen
import eu.kanade.presentation.more.settings.screen.translation.series.rememberSeriesTranslationLanguagesViewModel
import eu.kanade.presentation.util.LocalBackPress
import eu.kanade.tachiyomi.ui.base.viewmodel.rememberPageViewModel
import tachiyomi.i18n.*

class SettingsTranslationScreen : SearchableSettings() {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.translation_title

    override fun isOffered(graph: AppUiGraph): Boolean = graph.translationHostActions.knownEngines.isNotEmpty()

    @Composable
    override fun getPreferences(): List<Preference> = translationSettingsPreferences()

    @Composable
    override fun Content() {
        val context = currentPlatformContext()
        val linkOpener = LocalAppUiGraph.current.linkOpener
        val messages = rememberScreenMessages()
        val backPress = LocalBackPress.current
        val navigator = LocalNavigator.currentOrThrow
        val model = rememberTranslationSettingsViewModel()
        val preview by model.preview.collectAsState()
        val seriesLanguages by rememberSeriesTranslationLanguagesViewModel().series.collectAsState()

        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.onResume() }

        fun openEngines() = navigator.push(TranslationEnginePickerScreen())
        fun openLanguages(target: TranslationLanguagePickerTarget) =
            navigator.push(TranslationLanguagePickerScreen(target))
        fun present(result: TranslationHostActionResult) = messages.presentTranslationHostActionResult(context, result)

        TranslationSettingsContent(
            preview = preview,
            seriesLanguageCount = seriesLanguages?.size,
            controller = model.controller,
            onBack = backPress?.let { { it.invoke() } },
            onChooseEngine = ::openEngines,
            onChooseTarget = { openLanguages(TranslationLanguagePickerTarget.Profile) },
            onOpenSeriesLanguages = { navigator.push(SeriesTranslationLanguagesScreen()) },
            onChooseSource = { openLanguages(TranslationLanguagePickerTarget.PreviewSource) },
            onTextChange = model::setText,
            onExternalAction = { action ->
                when (action) {
                    TranslationSessionExternalAction.ChooseSourceLanguage ->
                        openLanguages(TranslationLanguagePickerTarget.PreviewSource)
                    TranslationSessionExternalAction.ChooseTargetLanguage ->
                        openLanguages(TranslationLanguagePickerTarget.Profile)
                    TranslationSessionExternalAction.ChooseEngine -> openEngines()
                    is TranslationSessionExternalAction.ConfirmProviderDisclosure ->
                        model.acknowledge(action.engine, action.disclosure, ::present)
                    is TranslationSessionExternalAction.DownloadModels ->
                        model.downloadModels(action.engine, action.models, ::present)
                    is TranslationSessionExternalAction.OpenSetup -> model.openSetup(action.engine, ::present)
                    is TranslationSessionExternalAction.OpenDocumentation ->
                        linkOpener.open(context, action.url, forceDefaultBrowser = true)
                }
            },
        )
    }
}

@Composable
internal fun Screen.rememberTranslationSettingsViewModel(): TranslationSettingsViewModel =
    rememberPageViewModel<SettingsTranslationScreen, TranslationSettingsViewModel>()
