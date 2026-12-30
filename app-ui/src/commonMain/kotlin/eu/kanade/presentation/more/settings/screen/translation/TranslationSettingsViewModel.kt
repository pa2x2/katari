package eu.kanade.presentation.more.settings.screen.translation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.language.api.tag.LanguageTag
import app.katari.translation.api.TranslationFeature
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.engine.TranslationEngineSelection
import app.katari.translation.api.host.TranslationHostActionResult
import app.katari.translation.api.host.TranslationHostActions
import app.katari.translation.api.language.TranslationDefaultTarget
import app.katari.translation.api.model.TranslationModelDescriptor
import app.katari.translation.api.provider.TranslationProviderDisclosure
import app.katari.translation.api.request.TranslationRequest
import app.katari.translation.api.request.TranslationSourceLanguageSelection
import app.katari.translation.api.request.TranslationTargetLanguageSelection
import app.katari.translation.ui.session.TranslationSessionController
import app.katari.translation.ui.session.TranslationSessionEnvironmentController
import app.katari.translation.ui.session.TranslationSessionExecutionMode
import app.katari.translation.ui.session.TranslationSessionInput
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.presentation.more.settings.screen.translation.state.TranslationPreviewState
import eu.kanade.presentation.more.settings.screen.translation.state.choice
import eu.kanade.presentation.more.settings.screen.translation.state.id
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class TranslationSettingsViewModel(
    feature: TranslationFeature,
    private val hostActions: TranslationHostActions,
) : ViewModel() {
    private val environment = TranslationSessionEnvironmentController(hostActions, viewModelScope)
    val engines = environment.engineStates
    val languageSupport = environment.languageSupport
    val controller = TranslationSessionController(
        feature = feature,
        parentScope = viewModelScope,
        executionMode = TranslationSessionExecutionMode.FollowProviderPolicy,
        selectionSettleDelayMillis = PREVIEW_DEBOUNCE_MILLIS,
    )
    private var retryAfterSetupResume = false
    private val mutablePreview = MutableStateFlow(TranslationPreviewState.initial(defaultTarget()))
    val preview = mutablePreview.asStateFlow()

    init {
        viewModelScope.launch {
            environment.inspection.map { it.choice() }.distinctUntilChanged().collect { engine ->
                updatePreview { it.copy(engine = engine) }
                environment.loadLanguageSupport(engine.id)
            }
        }
        viewModelScope.launch {
            hostActions.defaultTargetLanguage.changes().collect { updatePreview { it.into(defaultTarget()) } }
        }
    }

    fun setText(text: String) = updatePreview { it.copy(text = text) }

    fun setSourceLanguage(language: LanguageTag) = updatePreview { it.copy(sourceLanguage = language) }

    /** Translates into [language] in the whole profile, or into the app's language when null. */
    fun setTargetLanguage(language: LanguageTag?) = hostActions.setDefaultTargetLanguage(language)

    fun setEngine(engine: TranslationEngineId) {
        hostActions.setSelectedEngine(engine)
        environment.refreshEngineStates()
    }

    fun onResume() {
        environment.refreshEngineStates()
        if (retryAfterSetupResume) {
            retryAfterSetupResume = false
            controller.retry()
        }
    }

    fun acknowledge(
        engine: TranslationEngineId,
        disclosure: TranslationProviderDisclosure,
        onComplete: (TranslationHostActionResult) -> Unit,
    ) {
        performHostAction(onComplete) {
            hostActions.acknowledgeProviderDisclosure(engine, disclosure)
        }
    }

    fun downloadModels(
        engine: TranslationEngineId,
        models: List<TranslationModelDescriptor>,
        onComplete: (TranslationHostActionResult) -> Unit,
    ) {
        performHostAction(onComplete) {
            hostActions.downloadModels(engine, models)
        }
    }

    fun openSetup(
        engine: TranslationEngineId,
        onComplete: (TranslationHostActionResult) -> Unit,
    ) {
        performHostAction(
            onComplete = { result ->
                if (result is TranslationHostActionResult.SetupOpened) {
                    retryAfterSetupResume = true
                }
                onComplete(result)
            },
        ) {
            hostActions.openSetup(engine)
        }
    }

    override fun onCleared() {
        environment.close()
        controller.close()
    }

    fun retryLanguageSupport() {
        environment.retryLanguageSupport()
    }

    private fun defaultTarget(): TranslationDefaultTarget =
        hostActions.defaultTarget() ?: TranslationDefaultTarget(ENGLISH, followsAppLanguage = true)

    private fun updatePreview(transform: (TranslationPreviewState) -> TranslationPreviewState) {
        mutablePreview.update(transform)
        val state = mutablePreview.value
        controller.submit(
            TranslationSessionInput(
                request = TranslationRequest(
                    text = state.text,
                    sourceLanguage = TranslationSourceLanguageSelection.Explicit(state.sourceLanguage),
                    targetLanguage = TranslationTargetLanguageSelection.Explicit(state.targetLanguage),
                    engine = state.engine.id
                        ?.let(TranslationEngineSelection::Explicit)
                        ?: TranslationEngineSelection.ProfileDefault,
                ),
            ),
        )
    }

    private fun performHostAction(
        onComplete: (TranslationHostActionResult) -> Unit,
        action: suspend () -> TranslationHostActionResult,
    ) {
        viewModelScope.launch {
            val result = try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                logcat(LogPriority.WARN, error) { "Couldn't carry out an action of the translation settings" }
                TranslationHostActionResult.Failed
            }
            if (result == TranslationHostActionResult.Completed || result == TranslationHostActionResult.ModelsReady) {
                controller.retry()
            }
            onComplete(result)
        }
    }

    private companion object {
        val ENGLISH = LanguageTag.require("en")
        const val PREVIEW_DEBOUNCE_MILLIS = 400L
    }
}
