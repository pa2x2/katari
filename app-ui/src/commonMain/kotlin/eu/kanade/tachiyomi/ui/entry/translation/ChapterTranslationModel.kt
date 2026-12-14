package eu.kanade.tachiyomi.ui.entry.translation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.translate.EntryTranslateFeature
import app.katari.entry.interactions.translate.EntryTranslatePreparation
import app.katari.entry.interactions.translation.EntryTranslationLanguagesFeature
import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarResult
import app.katari.text.recognition.api.component.TextRecognitionComponentId
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.model.TranslationModelDescriptor
import app.katari.translation.api.provider.TranslationProviderDisclosure
import eu.kanade.presentation.entry.chapterwork.ChapterWorkItem
import eu.kanade.presentation.entry.translation.EntryTranslateSetupActions
import eu.kanade.presentation.entry.translation.EntryTranslateSetupSheet
import eu.kanade.presentation.entry.translation.EntryTranslateSetupState
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkHost
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkQueueing
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource

/**
 * Queueing of a screen's chapters for translation, with the sheet that settles prerequisites before chapters are
 * queued.
 */
class ChapterTranslationModel(
    private val host: ChapterWorkHost,
    private val feature: EntryTranslateFeature,
    private val languages: EntryTranslationLanguagesFeature,
    private val setupHost: EntryTranslateSetupHost,
) : ChapterWorkQueueing, EntryTranslateSetupActions {
    private val scope = host.scope

    private val mutableSheet = MutableStateFlow<EntryTranslateSetupState?>(null)

    /** The prerequisites sheet, shown while chapters wait for the user to settle what blocks their translation. */
    private val sheet: StateFlow<EntryTranslateSetupState?> = mutableSheet.asStateFlow()

    private var modelWait: Job? = null

    @Composable
    override fun Overlay() {
        val sheet by sheet.collectAsStateWithLifecycle()
        sheet?.let { EntryTranslateSetupSheet(it, this) }
    }

    override fun dismissSetup() {
        modelWait?.cancel()
        mutableSheet.value = null
    }

    override fun refreshSetup() {
        val sheet = mutableSheet.value ?: return
        scope.launch {
            prepare(sheet.items)?.let { prepared ->
                mutableSheet.update { it?.let { prepared.copy(working = it.working) } }
            }
        }
    }

    override fun confirmSetup() {
        val sheet = mutableSheet.value ?: return
        val ready = sheet.ready ?: return
        mutableSheet.value = null
        scope.launch { enqueue(sheet.items, ready) }
    }

    override fun choosePageLanguage(entry: Entry, language: LanguageTag) {
        scope.launch {
            val _ = languages.setContentLanguage(entry, language)
            refreshSetup()
        }
    }

    override fun chooseTargetLanguage(entry: Entry, language: LanguageTag) {
        scope.launch {
            val _ = languages.setTargetLanguage(entry, language)
            setupHost.recordRecentLanguage(language)
            refreshSetup()
        }
    }

    /** Downloads recognition models the user approved and prepares again once all of them are installed. */
    override fun approveRecognitionModels(approvals: List<ModelArtifactDownloadApproval>) {
        approvals.forEach(setupHost::downloadModel)
        modelWait?.cancel()
        mutableSheet.update { it?.copy(working = true) }
        modelWait = scope.launch {
            val models = approvals.map { it.artifact }
            combine(models.map(setupHost::observeModel)) { states -> states.all { it is ModelArtifactState.Installed } }
                .first { it }
            mutableSheet.update { it?.copy(working = false) }
            refreshSetup()
        }
    }

    override fun installPlatformModels(component: TextRecognitionComponentId, language: LanguageTag) {
        working { setupHost.installPlatformModels(component, language) }
    }

    override fun acknowledgeDisclosure(engine: TranslationEngineId, disclosure: TranslationProviderDisclosure) {
        working { setupHost.acknowledgeDisclosure(engine, disclosure) }
    }

    override fun downloadTranslationModels(engine: TranslationEngineId, models: List<TranslationModelDescriptor>) {
        working { setupHost.downloadTranslationModels(engine, models) }
    }

    override fun openTranslationSetup(engine: TranslationEngineId) {
        scope.launch { setupHost.openTranslationSetup(engine) }
    }

    override fun choosePipeline(context: PlatformContext, language: LanguageTag) {
        setupHost.openPipelineChoice(context, language)
    }

    override fun openTranslationSettings(context: PlatformContext) {
        setupHost.openTranslationSettings(context)
    }

    private fun working(action: suspend () -> Unit) {
        scope.launch {
            mutableSheet.update { it?.copy(working = true) }
            try {
                action()
            } finally {
                mutableSheet.update { it?.copy(working = false) }
            }
            refreshSetup()
        }
    }

    override fun queue(items: List<ChapterWorkItem>) {
        if (items.isEmpty()) return
        scope.launch {
            val prepared = prepare(items) ?: return@launch
            val ready = prepared.ready
            if (ready != null) {
                enqueue(items, ready)
            } else {
                mutableSheet.value = prepared
            }
        }
    }

    private suspend fun prepare(items: List<ChapterWorkItem>): EntryTranslateSetupState? {
        val preparations = items.map { it.entry }.distinctBy { it.id }
            .associateWith { entry -> feature.prepare(entry) ?: return null }
        return EntryTranslateSetupState(items, preparations, working = false)
    }

    private suspend fun enqueue(
        items: List<ChapterWorkItem>,
        ready: Map<Entry, EntryTranslatePreparation.Ready>,
    ) {
        items.groupBy { it.entry }.forEach { (entry, group) ->
            val setup = ready.getValue(entry).setup
            feature.translate(entry, group.map { it.chapter }, setup, startNow = false)
        }
        // Translation items wait for downloads queued after them, so they see those downloads finish.
        host.download(
            items.filter {
                it.downloadState == EntryDownloadState.NOT_DOWNLOADED || it.downloadState == EntryDownloadState.ERROR
            },
        )
        scope.launch {
            val result = host.snackbarHostState.showSnackbar(
                message = host.context.pluralStringResource(
                    MR.plurals.chapter_translation_queued,
                    items.size,
                    items.size,
                ),
                actionLabel = host.context.stringResource(MR.strings.action_undo),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) feature.cancel(items.map { it.id })
        }
    }
}
