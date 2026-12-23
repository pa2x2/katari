package app.katari.entry.translation.ui.setup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.translate.EntryTranslateFeature
import app.katari.entry.interactions.translate.EntryTranslatePreparation
import app.katari.entry.interactions.translate.EntryTranslateRequirement
import app.katari.entry.interactions.translation.EntryTranslationLanguagesFeature
import app.katari.entry.translation.ui.setup.host.EntryTranslateSettingsScreens
import app.katari.entry.translation.ui.setup.sheet.EntryTranslateSetupSheet
import app.katari.entry.translation.ui.setup.sheet.PendingFix
import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.text.recognition.api.host.TextRecognitionHostActions
import app.katari.text.recognition.api.preparation.TextRecognitionPreparation
import app.katari.translation.api.engine.TranslationEngineBuildAvailability
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.engine.TranslationEngineInspection
import app.katari.translation.api.host.TranslationHostActions
import app.katari.translation.api.preparation.TranslationPreparation
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.Entry

/**
 * Settles what translating chapters needs before it starts, on the screen that shows its [Overlay]: a sheet lists
 * everything missing, each with its fix, and the fixes are carried out here.
 */
class EntryTranslateSetupController private constructor(
    private val scope: CoroutineScope,
    private val services: Factory,
) {
    @Inject
    class Factory(
        internal val feature: EntryTranslateFeature,
        internal val languages: EntryTranslationLanguagesFeature,
        internal val translation: TranslationHostActions,
        internal val recognition: TextRecognitionHostActions,
        internal val models: ModelArtifactStore,
        internal val screens: EntryTranslateSettingsScreens,
    ) {
        fun create(scope: CoroutineScope) = EntryTranslateSetupController(scope, this)
    }

    private val mutableSheet = MutableStateFlow<EntryTranslateSetupState?>(null)

    /** The sheet, while something is missing and the person hasn't closed it. */
    val sheet: StateFlow<EntryTranslateSetupState?> = mutableSheet.asStateFlow()

    private val mutableOpenFix = MutableStateFlow<PendingFix?>(null)

    /**
     * The fix whose dialog or picker is open over the sheet. Kept here because the sheet itself is gone while an engine's
     * own setup, opened from the picker, covers the screen.
     */
    internal val openFix: StateFlow<PendingFix?> = mutableOpenFix.asStateFlow()

    private val mutableFixes = MutableSharedFlow<Unit>()

    /** Emits when a fix started from the sheet is through, which may be long after the sheet was closed. */
    val fixes: SharedFlow<Unit> = mutableFixes.asSharedFlow()

    private var answer: CompletableDeferred<Map<EntryTranslateGroup, EntryTranslatePreparation.Ready>?>? = null

    @Composable
    fun Overlay() {
        val state by sheet.collectAsState()
        state?.let { EntryTranslateSetupSheet(it, this) }
    }

    /**
     * What to translate [groups] with: at once where nothing is missing, and otherwise when the person confirms the
     * sheet with everything settled. Null when they close it, or when the entries can't be translated.
     */
    suspend fun settle(
        groups: Set<EntryTranslateGroup>,
        purpose: EntryTranslateSetupPurpose,
    ): Map<EntryTranslateGroup, EntryTranslatePreparation.Ready>? {
        val preparations = prepare(groups) ?: return null
        preparations.ready()?.let { return it }
        answer?.complete(null)
        val pending = CompletableDeferred<Map<EntryTranslateGroup, EntryTranslatePreparation.Ready>?>()
        answer = pending
        mutableSheet.value = EntryTranslateSetupState(purpose, preparations)
        return try {
            pending.await()
        } finally {
            if (answer === pending) {
                answer = null
                mutableSheet.value = null
                closeFix()
            }
        }
    }

    /** What [groups] would be translated with, or what they still need; null when one can't be translated. */
    suspend fun prepare(
        groups: Set<EntryTranslateGroup>,
    ): Map<EntryTranslateGroup, EntryTranslatePreparation>? {
        val preparations = preparations()
        return groups.associateWith { preparations.of(it) ?: return null }
    }

    internal fun preparations() = EntryTranslatePreparations(services.feature, services.languages)

    /** Opens the setup of [engine] and waits for it to find that the engine works; false when it can't tell. */
    suspend fun setUpEngine(engine: TranslationEngineId): Boolean = coroutineScope {
        // Listens before the setup opens, as nothing is emitted again for a late listener
        val completion = async(start = CoroutineStart.UNDISPATCHED) {
            services.translation.setupCompletions(engine).firstOrNull()
        }
        val _ = services.translation.openSetup(engine)
        completion.await() != null
    }

    internal fun dismiss() {
        answer?.complete(null)
    }

    internal fun confirm() {
        mutableSheet.value?.ready?.let { answer?.complete(it) }
    }

    internal fun openFix(fix: PendingFix) {
        mutableOpenFix.value = fix
    }

    internal fun closeFix() {
        mutableOpenFix.value = null
    }

    /** Prepares again, for example after the person returned from settings. */
    internal fun refresh() {
        scope.launch { refreshNow() }
    }

    internal fun choosePageLanguage(entries: List<Entry>, language: LanguageTag) = fix {
        entries.forEach { val _ = services.languages.setContentLanguage(it, language) }
        services.translation.recordRecentLanguage(language)
    }

    internal fun chooseTargetLanguage(entries: List<Entry>, language: LanguageTag) = fix {
        entries.forEach { val _ = services.languages.setTargetLanguage(it, language) }
        services.translation.recordRecentLanguage(language)
    }

    /** The names of the engines this build has besides the one the profile uses. */
    internal val otherEngines: List<String>
        get() = services.translation.knownEngines
            .filter { it.buildAvailability is TranslationEngineBuildAvailability.Included }
            .filter { it.id != services.translation.selectedEngine.get() }
            .map { it.engineName }

    internal fun inspectEngines(): Flow<TranslationEngineInspection> = services.translation.inspectEngineStates()

    /** Makes [engine] the profile's, which the chapters then use whatever was chosen for them alone. */
    internal fun chooseEngine(engine: TranslationEngineId) = fix {
        services.translation.setSelectedEngine(engine)
        mutableSheet.update { state ->
            state?.copy(preparations = state.preparations.mapKeys { (group, _) -> group.copy(engine = null) })
        }
    }

    internal fun observeModels(models: List<ModelArtifactDescriptor>): Flow<List<ModelArtifactState>> =
        combine(models.map(services.models::observe)) { it.toList() }

    internal fun downloadRecognitionModels(
        requirement: EntryTranslateRequirement,
        approvals: List<ModelArtifactDownloadApproval>,
    ) = fix(requirement) {
        approvals.forEach(services.models::download)
        val _ = observeModels(approvals.map { it.artifact }).first { states ->
            states.all { it is ModelArtifactState.Installed } || states.any { it is ModelArtifactState.Failed }
        }
    }

    internal fun installPlatformModels(
        requirement: EntryTranslateRequirement,
        models: TextRecognitionPreparation.PlatformModelsRequired,
    ) = fix(requirement) {
        val _ = services.recognition.installPlatformModels(models.component, models.language)
    }

    internal fun acceptDisclosure(
        requirement: EntryTranslateRequirement,
        disclosure: TranslationPreparation.ProviderDisclosureRequired,
    ) = fix(requirement) {
        val _ = services.translation.acknowledgeProviderDisclosure(disclosure.engine, disclosure.disclosure)
    }

    internal fun downloadTranslationModels(
        requirement: EntryTranslateRequirement,
        models: TranslationPreparation.ModelDownloadRequired,
    ) = fix(requirement) {
        val _ = services.translation.downloadModels(models.engine, models.models)
    }

    internal fun openEngineSetup(engine: TranslationEngineId) {
        scope.launch { val _ = services.translation.openSetup(engine) }
    }

    internal fun openPipelineChoice(context: PlatformContext, language: LanguageTag) =
        services.screens.openPipelineChoice(context, language)

    /** Runs [action], marking [requirement] as being settled meanwhile, and looks at what is missing again. */
    private fun fix(requirement: EntryTranslateRequirement? = null, action: suspend () -> Unit) {
        scope.launch {
            requirement?.let { mark -> mutableSheet.update { it?.copy(underWay = it.underWay + mark) } }
            try {
                action()
            } finally {
                requirement?.let { mark -> mutableSheet.update { it?.copy(underWay = it.underWay - mark) } }
            }
            refreshNow()
            mutableFixes.emit(Unit)
        }
    }

    private suspend fun refreshNow() {
        val groups = mutableSheet.value?.preparations?.keys ?: return
        val preparations = prepare(groups) ?: return
        mutableSheet.update {
            it?.takeIf { sheet -> sheet.preparations.keys == groups }?.copy(preparations = preparations)
                ?: it
        }
    }
}
