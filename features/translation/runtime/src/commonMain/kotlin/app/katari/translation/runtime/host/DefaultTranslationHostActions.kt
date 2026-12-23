package app.katari.translation.runtime.host

import app.katari.language.api.tag.LanguageTag
import app.katari.translation.api.availability.TranslationDeviceAvailability
import app.katari.translation.api.engine.KnownTranslationEngine
import app.katari.translation.api.engine.TranslationEngineAction
import app.katari.translation.api.engine.TranslationEngineBuildAvailability
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.engine.TranslationEngineInspection
import app.katari.translation.api.engine.TranslationEngineProblem
import app.katari.translation.api.engine.TranslationEngineState
import app.katari.translation.api.engine.TranslationEngineStatus
import app.katari.translation.api.engine.failure
import app.katari.translation.api.engine.translationEngineName
import app.katari.translation.api.host.TranslationHostActionResult
import app.katari.translation.api.host.TranslationHostActions
import app.katari.translation.api.language.TranslationDefaultTarget
import app.katari.translation.api.language.TranslationLanguageSupportInspection
import app.katari.translation.api.model.TranslationModelDescriptor
import app.katari.translation.api.model.TranslationModelOperationResult
import app.katari.translation.api.preparation.TranslationUnavailableReason
import app.katari.translation.api.provider.TranslationProviderDisclosure
import app.katari.translation.api.request.TranslationTargetLanguageSelection
import app.katari.translation.runtime.feature.TranslationDefaultTargetLanguageResolver
import app.katari.translation.runtime.preference.ProfileTranslationPreferences
import app.katari.translation.runtime.preference.withRecentUse
import app.katari.translation.runtime.selection.ProfileTranslationEngineResolver
import app.katari.translation.spi.engine.KnownTranslationEngineCatalog
import app.katari.translation.spi.engine.TranslationEngine
import app.katari.translation.spi.engine.TranslationEngineDeviceAvailability
import app.katari.translation.spi.engine.TranslationEngineRegistry
import app.katari.translation.spi.setup.TranslationEngineSetup
import app.katari.translation.spi.setup.TranslationEngineSetupRegistry
import app.katari.translation.spi.setup.TranslationSetupResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.util.system.logcat
import java.util.concurrent.atomic.AtomicBoolean

internal class DefaultTranslationHostActions(
    private val preferences: ProfileTranslationPreferences,
    private val engineRegistry: TranslationEngineRegistry,
    knownEngineCatalog: KnownTranslationEngineCatalog,
    private val setupRegistry: TranslationEngineSetupRegistry,
    private val profileEngineResolver: ProfileTranslationEngineResolver,
    private val defaultTargetResolver: TranslationDefaultTargetLanguageResolver,
    inspectionDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val inspectionTimeoutMillis: Long = DEFAULT_ENGINE_INSPECTION_TIMEOUT_MILLIS,
) : TranslationHostActions {
    private val inspectionScope = CoroutineScope(SupervisorJob() + inspectionDispatcher)
    override val knownEngines: List<KnownTranslationEngine> = knownEngineCatalog.knownEngines
    override val selectedEngine: Preference<TranslationEngineId> = preferences.engine
    override val defaultTargetLanguage: Preference<TranslationTargetLanguageSelection> = preferences.targetLanguage
    override val recentLanguages: Preference<List<LanguageTag>> = preferences.recentLanguages

    init {
        require(inspectionTimeoutMillis > 0)
    }

    override fun defaultTarget(): TranslationDefaultTarget? = defaultTargetResolver.resolve()

    override fun recordRecentLanguage(language: LanguageTag) {
        recentLanguages.set(recentLanguages.get().withRecentUse(language))
    }

    override suspend fun deviceAvailability(): TranslationDeviceAvailability {
        if (!profileEngineResolver.isExplicitlySelected()) {
            return if (profileEngineResolver.resolve() != null) {
                TranslationDeviceAvailability.Available
            } else {
                TranslationDeviceAvailability.EngineNotConfigured
            }
        }
        val selected = selectedEngine.get()
        val engine = engineRegistry.find(selected)
            ?: return knownEngines.find { it.id == selected }
                ?.let { known ->
                    TranslationDeviceAvailability.SelectedEngineUnavailable(
                        known.failure(TranslationEngineProblem.Failed),
                    )
                }
                ?: TranslationDeviceAvailability.SelectedEngineMissing(translationEngineName(selected, knownEngines))
        fun unavailable(problem: TranslationEngineProblem) =
            TranslationDeviceAvailability.SelectedEngineUnavailable(engine.catalogEntry.failure(problem))
        return try {
            when (val availability = engine.inspectDevice()) {
                TranslationEngineDeviceAvailability.Available -> TranslationDeviceAvailability.Available
                TranslationEngineDeviceAvailability.NotInstalled -> unavailable(TranslationEngineProblem.NotInstalled)
                is TranslationEngineDeviceAvailability.ConfigurationRequired ->
                    TranslationDeviceAvailability.SelectedEngineNeedsSetup(engine.catalogEntry.engineName)
                TranslationEngineDeviceAvailability.ServiceMissing ->
                    TranslationDeviceAvailability.TranslationServiceMissing
                is TranslationEngineDeviceAvailability.Unavailable -> unavailable(availability.problem)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logcat(LogPriority.WARN, error) { "Couldn't inspect ${selected.value}" }
            unavailable(TranslationEngineProblem.Failed)
        }
    }

    override suspend fun inspectEngines(): TranslationEngineInspection = inspectEngineStates().last()

    override fun inspectEngineStates(): Flow<TranslationEngineInspection> = flow {
        var states = knownEngines.map(::initialEngineState)
        emit(states.toInspection())

        val pending = states.mapIndexedNotNull { index, state ->
            engineRegistry.find(state.engine.id)
                ?.takeIf { state.status == TranslationEngineStatus.Checking }
                ?.let { PendingEngineInspection(index, it) }
        }
        if (pending.isEmpty()) return@flow

        val updates = Channel<IndexedValue<TranslationEngineState>>(capacity = pending.size)
        val jobs = pending.flatMap { pendingInspection ->
            val accepted = AtomicBoolean()
            val providerJob = inspectionScope.launch {
                val inspected = inspectedEngineState(pendingInspection.engine)
                if (accepted.compareAndSet(false, true)) {
                    updates.trySend(IndexedValue(pendingInspection.index, inspected))
                }
            }
            val timeoutJob = inspectionScope.launch {
                delay(inspectionTimeoutMillis)
                if (accepted.compareAndSet(false, true)) {
                    providerJob.cancel()
                    updates.trySend(
                        IndexedValue(
                            pendingInspection.index,
                            timedOutEngineState(pendingInspection.engine),
                        ),
                    )
                }
            }
            listOf(providerJob, timeoutJob)
        }

        try {
            repeat(pending.size) {
                val update = updates.receive()
                states = states.toMutableList().apply {
                    this[update.index] = update.value
                }
                emit(states.toInspection())
            }
        } finally {
            jobs.forEach(Job::cancel)
            updates.cancel()
        }
    }

    override suspend fun inspectLanguageSupport(
        engine: TranslationEngineId,
    ): TranslationLanguageSupportInspection {
        val installed = engineRegistry.find(engine)
            ?: return TranslationLanguageSupportInspection.Unavailable(
                "Translation engine is not available",
            )
        return try {
            installed.inspectLanguageSupport()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            TranslationLanguageSupportInspection.Unavailable(
                "Translation languages could not be inspected",
            )
        }
    }

    override suspend fun acknowledgeProviderDisclosure(
        engine: TranslationEngineId,
        disclosure: TranslationProviderDisclosure,
    ): TranslationHostActionResult = performSetup(engine) {
        acknowledge(disclosure)
        TranslationHostActionResult.Completed
    }

    override suspend fun downloadModels(
        engine: TranslationEngineId,
        models: List<TranslationModelDescriptor>,
        allowMeteredNetwork: Boolean,
    ): TranslationHostActionResult = performSetup(engine) {
        when (
            val result = downloadModels(
                models = models.mapTo(mutableSetOf()) { it.id },
                allowMeteredNetwork = allowMeteredNetwork,
            )
        ) {
            TranslationModelOperationResult.Completed -> TranslationHostActionResult.ModelsReady
            is TranslationModelOperationResult.Failed -> TranslationHostActionResult.ModelsFailed(result.reason)
        }
    }

    override fun supportsSetup(engine: TranslationEngineId): Boolean =
        setupRegistry.findSetup(engine)?.supportsSetup == true

    override suspend fun openSetup(engine: TranslationEngineId): TranslationHostActionResult =
        performSetup(engine) {
            when (val result = openSetup()) {
                is TranslationSetupResult.Opened ->
                    TranslationHostActionResult.SetupOpened(result.destination)
                TranslationSetupResult.Unsupported -> TranslationHostActionResult.SetupUnsupported
                TranslationSetupResult.ServiceMissing -> TranslationHostActionResult.ServiceMissing
                TranslationSetupResult.SettingsUnavailable -> TranslationHostActionResult.SettingsUnavailable
                is TranslationSetupResult.Failed -> TranslationHostActionResult.Failed(result.reason)
            }
        }

    override fun setupCompletions(engine: TranslationEngineId): Flow<Unit> =
        setupRegistry.findSetup(engine)?.completions ?: emptyFlow()

    override fun usesNetwork(engine: TranslationEngineId): Boolean = engineRegistry.find(engine)?.usesNetwork == true

    override fun setSelectedEngine(engine: TranslationEngineId) {
        selectedEngine.set(engine)
    }

    override fun setDefaultTargetLanguage(language: LanguageTag?) {
        defaultTargetLanguage.set(
            language?.let(TranslationTargetLanguageSelection::Explicit)
                ?: TranslationTargetLanguageSelection.Default,
        )
    }

    private suspend fun performSetup(
        engine: TranslationEngineId,
        action: suspend TranslationEngineSetup.() -> TranslationHostActionResult,
    ): TranslationHostActionResult {
        val setup = setupRegistry.findSetup(engine) ?: return TranslationHostActionResult.SetupUnsupported
        return try {
            setup.action()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            TranslationHostActionResult.Failed("Unexpected translation setup failure")
        }
    }

    private suspend fun inspectEngineState(
        engine: TranslationEngine,
    ): TranslationEngineStatus {
        return try {
            when (val availability = engine.inspectDevice()) {
                TranslationEngineDeviceAvailability.Available -> TranslationEngineStatus.Ready
                TranslationEngineDeviceAvailability.NotInstalled -> TranslationEngineStatus.NotInstalled
                is TranslationEngineDeviceAvailability.ConfigurationRequired ->
                    TranslationEngineStatus.ConfigurationRequired(availability.reason)
                TranslationEngineDeviceAvailability.ServiceMissing ->
                    TranslationEngineStatus.Unavailable(TranslationUnavailableReason.ServiceMissing)
                is TranslationEngineDeviceAvailability.Unavailable ->
                    engine.catalogEntry.unavailable(availability.problem)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logcat(LogPriority.WARN, error) { "Couldn't inspect ${engine.catalogEntry.id.value}" }
            engine.catalogEntry.unavailable(TranslationEngineProblem.Failed)
        }
    }

    private fun initialEngineState(known: KnownTranslationEngine): TranslationEngineState {
        val engine = engineRegistry.find(known.id)
        // The build availability says why an engine is left out, so what is reported here only marks it unusable
        val status = if (engine == null) {
            known.unavailable(TranslationEngineProblem.Failed)
        } else {
            TranslationEngineStatus.Checking
        }
        return engineState(known, engine, status)
    }

    private fun KnownTranslationEngine.unavailable(problem: TranslationEngineProblem) =
        TranslationEngineStatus.Unavailable(TranslationUnavailableReason.EngineUnavailable(failure(problem)))

    private suspend fun inspectedEngineState(
        engine: TranslationEngine,
    ): TranslationEngineState = engineState(
        known = engine.catalogEntry,
        engine = engine,
        status = inspectEngineState(engine),
    )

    private fun timedOutEngineState(
        engine: TranslationEngine,
    ): TranslationEngineState = engineState(
        known = engine.catalogEntry,
        engine = engine,
        status = engine.catalogEntry.unavailable(TranslationEngineProblem.TimedOut),
    )

    private fun engineState(
        known: KnownTranslationEngine,
        engine: TranslationEngine?,
        status: TranslationEngineStatus,
    ): TranslationEngineState {
        val supportsSetup = setupRegistry.findSetup(known.id)?.supportsSetup == true
        return TranslationEngineState(
            engine = known,
            presentation = engine?.presentation,
            status = status,
            action = when {
                !supportsSetup || status == TranslationEngineStatus.Checking -> null
                status is TranslationEngineStatus.NotInstalled -> TranslationEngineAction.Install
                status is TranslationEngineStatus.ConfigurationRequired -> TranslationEngineAction.Configure
                else -> TranslationEngineAction.Setup
            },
        )
    }

    private fun List<TranslationEngineState>.toInspection(): TranslationEngineInspection {
        val preferredState = firstOrNull { it.engine.id == selectedEngine.get() }
        val selectionResolved = profileEngineResolver.isExplicitlySelected() ||
            preferredState?.status != TranslationEngineStatus.Checking
        return TranslationEngineInspection(
            engines = this,
            selectedEngine = takeIf { selectionResolved }
                ?.let(profileEngineResolver::resolve),
            selectionResolved = selectionResolved,
        )
    }

    private data class PendingEngineInspection(
        val index: Int,
        val engine: TranslationEngine,
    )

    private companion object {
        const val DEFAULT_ENGINE_INSPECTION_TIMEOUT_MILLIS = 10_000L
    }
}
