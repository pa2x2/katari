package app.katari.translation.runtime

import app.katari.language.api.tag.LanguageTag
import app.katari.translation.api.engine.KnownTranslationEngine
import app.katari.translation.api.engine.TranslationEngineArtwork
import app.katari.translation.api.engine.TranslationEngineBuildAvailability
import app.katari.translation.api.engine.TranslationEngineDetails
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.engine.TranslationEngineProblem
import app.katari.translation.api.engine.TranslationEngineSelection
import app.katari.translation.api.engine.TranslationProviderId
import app.katari.translation.api.engine.failure
import app.katari.translation.api.language.TranslationLanguageSupport
import app.katari.translation.api.language.TranslationLanguageSupportInspection
import app.katari.translation.api.preparation.TranslationPreparation
import app.katari.translation.api.preparation.TranslationRejectionReason
import app.katari.translation.api.preparation.TranslationSystemSetupReason
import app.katari.translation.api.preparation.TranslationUnavailableReason
import app.katari.translation.api.provider.TranslationInvocationPolicy
import app.katari.translation.api.provider.TranslationProviderPresentation
import app.katari.translation.api.request.ResolvedTranslationRoute
import app.katari.translation.api.request.TranslationBatch
import app.katari.translation.api.request.TranslationContext
import app.katari.translation.api.request.TranslationRequest
import app.katari.translation.api.request.TranslationSourceLanguageSelection
import app.katari.translation.api.request.TranslationTargetLanguageSelection
import app.katari.translation.api.request.TranslationWorkContext
import app.katari.translation.api.result.TranslationBatchUpdate
import app.katari.translation.api.result.TranslationExecution
import app.katari.translation.api.result.TranslationFailureReason
import app.katari.translation.runtime.cache.TranslationResultCache
import app.katari.translation.runtime.feature.DefaultTranslationFeature
import app.katari.translation.runtime.feature.TranslationDefaultTargetLanguageResolver
import app.katari.translation.runtime.registry.DefaultTranslationEngineRegistry
import app.katari.translation.spi.contribution.TranslationEngineContribution
import app.katari.translation.spi.engine.ContextualTranslationEngine
import app.katari.translation.spi.engine.ReadyTranslationEngineRequest
import app.katari.translation.spi.engine.TranslationContextElement
import app.katari.translation.spi.engine.TranslationEngine
import app.katari.translation.spi.engine.TranslationEngineBatchExecution
import app.katari.translation.spi.engine.TranslationEngineDeviceAvailability
import app.katari.translation.spi.engine.TranslationEngineExecution
import app.katari.translation.spi.engine.TranslationEnginePreparation
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.i18n.*
import java.io.File

class DefaultTranslationFeatureTest {
    @TempDir
    lateinit var cacheDirectory: File

    @Test
    fun `a repeated translation is answered from the cache but a failed one is translated again`() = runTest {
        val engine = FakeTranslationEngine()
        val registry = DefaultTranslationEngineRegistry(listOf(TranslationEngineContribution(engine)))
        val cache = TranslationResultCache({ cacheDirectory }, maximumBytes = 1_000_000)
        val first = feature(registry, resultCache = cache)
        val firstResult = first.translate(
            (first.prepare(explicitRequest()) as TranslationPreparation.Ready).translation,
        )

        val second = feature(registry, resultCache = TranslationResultCache({ cacheDirectory }, 1_000_000))
        val secondResult = second.translate(
            (second.prepare(explicitRequest()) as TranslationPreparation.Ready).translation,
        )

        secondResult shouldBe firstResult
        engine.translationCount shouldBe 1

        val failing =
            FakeTranslationEngine(execution = TranslationEngineExecution.Failed(TranslationEngineProblem.NoNetwork))
        val failingFeature = feature(
            DefaultTranslationEngineRegistry(listOf(TranslationEngineContribution(failing))),
            resultCache = TranslationResultCache({ cacheDirectory }, 1_000_000),
        )
        repeat(2) {
            val _ = failingFeature.translate(
                (failingFeature.prepare(explicitRequest(text = "Goodbye")) as TranslationPreparation.Ready).translation,
            )
        }
        failing.translationCount shouldBe 2
    }

    @Test
    fun `input limits count Unicode code points and never truncate`() = runTest {
        val engine = FakeTranslationEngine(maximumInputCodePoints = 2)
        val request = explicitRequest(text = "😀😀😀")

        feature(engine).prepare(request) shouldBe TranslationPreparation.Rejected(
            TranslationRejectionReason.InputTooLarge(
                actualCodePoints = 3,
                maximumCodePoints = 2,
            ),
        )
        engine.preparedRoute shouldBe null
    }

    @Test
    fun `coroutine cancellation is not converted into a provider failure`() = runTest {
        val engine = FakeTranslationEngine(
            executionBlock = { awaitCancellation() },
        )
        val feature = feature(engine)
        val ready = (feature.prepare(explicitRequest()) as TranslationPreparation.Ready).translation

        val execution = async { feature.translate(ready) }
        execution.cancel()

        shouldThrow<CancellationException> { execution.await() }
    }

    @Test
    fun `an unavailable or failing selected engine is never replaced by another`() = runTest {
        val selected = FakeTranslationEngine(
            catalogEntry = knownEngine("selected"),
            preparation = TranslationEnginePreparation.Unavailable(
                TranslationUnavailableReason.ServiceMissing,
            ),
        )
        val fallback = FakeTranslationEngine(catalogEntry = knownEngine("fallback"))
        val feature = feature(
            DefaultTranslationEngineRegistry(
                listOf(
                    TranslationEngineContribution(selected),
                    TranslationEngineContribution(fallback),
                ),
            ),
        )
        val request = explicitRequest().copy(
            engine = TranslationEngineSelection.Explicit(selected.catalogEntry.id),
        )

        feature.prepare(request) shouldBe TranslationPreparation.Unavailable(
            TranslationUnavailableReason.ServiceMissing,
        )
        fallback.preparationCount shouldBe 0

        val failing = FakeTranslationEngine(
            catalogEntry = knownEngine("failing"),
            execution = TranslationEngineExecution.Failed(TranslationEngineProblem.TimedOut),
        )
        val failingFeature = feature(
            DefaultTranslationEngineRegistry(
                listOf(TranslationEngineContribution(failing), TranslationEngineContribution(fallback)),
            ),
        )
        val ready = (
            failingFeature.prepare(
                explicitRequest().copy(engine = TranslationEngineSelection.Explicit(failing.catalogEntry.id)),
            ) as TranslationPreparation.Ready
            ).translation

        failingFeature.translate(ready) shouldBe TranslationExecution.Failed(
            TranslationFailureReason.EngineFailed(failing.catalogEntry.failure(TranslationEngineProblem.TimedOut)),
        )
        fallback.translationCount shouldBe 0
    }

    @Test
    fun `execution revalidates preparation and never runs a stale provider handle`() = runTest {
        val engine = FakeTranslationEngine(
            revalidation = TranslationEnginePreparation.SystemSetupRequired(
                TranslationSystemSetupReason.ServiceDisabled,
            ),
        )
        val feature = feature(engine)
        val ready = (feature.prepare(explicitRequest()) as TranslationPreparation.Ready).translation

        feature.translate(ready) shouldBe TranslationExecution.PreparationChanged(
            TranslationPreparation.SystemSetupRequired(
                engine = ENGINE_ID,
                presentation = PRESENTATION,
                reason = TranslationSystemSetupReason.ServiceDisabled,
            ),
        )
        engine.translationCount shouldBe 0
    }

    @Test
    fun `a translation is reused in another context only when the engine read nothing that differs`() = runTest {
        val plain = FakeTranslationEngine()
        val contextual = FakeContextualEngine()
        val feature = feature(
            DefaultTranslationEngineRegistry(
                listOf(TranslationEngineContribution(plain), TranslationEngineContribution(contextual)),
            ),
            resultCache = TranslationResultCache({ cacheDirectory }, maximumBytes = 1_000_000),
        )
        val morning = TranslationContext(TranslationWorkContext("First work"), precedingText = listOf("Morning"))
        val otherWork = morning.copy(work = TranslationWorkContext("Second work"))
        val evening = morning.copy(precedingText = listOf("Evening"))

        listOf(morning, evening).forEach { context ->
            feature.translateBatch(TranslationBatch(route(plain), listOf("Hello"), context)).toList() shouldBe
                listOf(TranslationBatchUpdate.Translated(0, "translated"))
        }
        plain.translationCount shouldBe 1

        listOf(morning, otherWork, evening).forEach { context ->
            feature.translateBatch(TranslationBatch(route(contextual), listOf("Hello", "World"), context)).toList()
        }
        // The engine reads preceding text but not the work, so only the evening differs for it.
        contextual.contexts shouldBe listOf(
            TranslationContext(precedingText = listOf("Morning")),
            TranslationContext(precedingText = listOf("Evening")),
        )
    }

    @Test
    fun `translations that do not answer every text are dropped instead of landing on the wrong texts`() = runTest {
        val contextual = FakeContextualEngine(answer = { segments -> segments.drop(1) })
        val feature = feature(
            DefaultTranslationEngineRegistry(listOf(TranslationEngineContribution(contextual))),
            resultCache = TranslationResultCache({ cacheDirectory }, maximumBytes = 1_000_000),
        )
        val batch = TranslationBatch(route(contextual), listOf("Hello", "World"))

        repeat(2) {
            feature.translateBatch(batch).toList() shouldBe
                listOf(TranslationBatchUpdate.Failed(0), TranslationBatchUpdate.Failed(1))
        }
        contextual.contexts.size shouldBe 2
    }

    @Test
    fun `a call the engine fails ends the batch with its reason instead of passing for untranslated texts`() = runTest {
        val contextual = FakeContextualEngine(failure = TranslationEngineProblem.QuotaUsedUp)
        val feature = feature(DefaultTranslationEngineRegistry(listOf(TranslationEngineContribution(contextual))))

        feature.translateBatch(TranslationBatch(route(contextual), listOf("Hello", "World"))).toList() shouldBe
            listOf(
                TranslationBatchUpdate.EngineFailed(
                    contextual.catalogEntry.failure(TranslationEngineProblem.QuotaUsedUp),
                ),
            )
    }

    @Test
    fun `an engine that breaks off ends the batch while a text it has no answer for is only passed over`() = runTest {
        val answers = ArrayDeque(
            listOf(
                TranslationEngineExecution.NoTranslation,
                TranslationEngineExecution.Success("Mundo"),
                TranslationEngineExecution.Failed(TranslationEngineProblem.Unreachable),
            ),
        )
        val engine = FakeTranslationEngine(executionBlock = { answers.removeFirst() })
        val batch = TranslationBatch(route(engine), listOf("…", "World", "Hello", "Bye"))

        feature(engine).translateBatch(batch).toList() shouldBe
            listOf(
                TranslationBatchUpdate.Failed(0),
                TranslationBatchUpdate.Translated(1, "Mundo"),
                TranslationBatchUpdate.EngineFailed(
                    engine.catalogEntry.failure(TranslationEngineProblem.Unreachable),
                ),
            )
    }

    private fun route(engine: TranslationEngine) = ResolvedTranslationRoute(ENGLISH, SPANISH, engine.catalogEntry.id)

    private fun feature(engine: TranslationEngine): DefaultTranslationFeature {
        return feature(DefaultTranslationEngineRegistry(listOf(TranslationEngineContribution(engine))))
    }

    private fun feature(
        registry: DefaultTranslationEngineRegistry,
        resultCache: TranslationResultCache? = null,
    ): DefaultTranslationFeature {
        return DefaultTranslationFeature(
            engineRegistry = registry,
            knownEngineCatalog = registry,
            textLanguageDetectors = emptyList(),
            defaultTargetLanguageResolver = TranslationDefaultTargetLanguageResolver { null },
            selectedEngine = { ENGINE_ID },
            resultCache = resultCache,
            ioDispatcher = Dispatchers.Unconfined,
        )
    }

    private fun explicitRequest(text: String = "Hello") = TranslationRequest(
        text = text,
        sourceLanguage = TranslationSourceLanguageSelection.Explicit(ENGLISH),
        targetLanguage = TranslationTargetLanguageSelection.Explicit(SPANISH),
        engine = TranslationEngineSelection.Explicit(ENGINE_ID),
    )

    private class FakeTranslationEngine(
        private val preparation: TranslationEnginePreparation = TranslationEnginePreparation.Ready(FakeReady),
        private val revalidation: TranslationEnginePreparation? = null,
        private val execution: TranslationEngineExecution = TranslationEngineExecution.Success("translated"),
        private val executionBlock: (suspend () -> TranslationEngineExecution)? = null,
        override val maximumInputCodePoints: Int? = null,
        override val catalogEntry: KnownTranslationEngine = KNOWN_ENGINE,
    ) : TranslationEngine {
        override val presentation = presentation(catalogEntry)
        var preparedRoute: ResolvedTranslationRoute? = null
        var preparationCount = 0
        var translationCount = 0

        override suspend fun inspectDevice() = TranslationEngineDeviceAvailability.Available

        override suspend fun inspectLanguageSupport() =
            TranslationLanguageSupportInspection.Available(
                TranslationLanguageSupport.AnyLanguage,
            )

        override suspend fun prepare(route: ResolvedTranslationRoute): TranslationEnginePreparation {
            preparedRoute = route
            preparationCount += 1
            return preparation
        }

        override suspend fun revalidate(ready: ReadyTranslationEngineRequest): TranslationEnginePreparation {
            return revalidation ?: TranslationEnginePreparation.Ready(ready)
        }

        override suspend fun translate(ready: ReadyTranslationEngineRequest, text: String): TranslationEngineExecution {
            translationCount += 1
            return executionBlock?.invoke() ?: execution
        }
    }

    private class FakeContextualEngine(
        private val answer: (List<String>) -> List<String> = { segments -> segments.map { "translated $it" } },
        private val failure: TranslationEngineProblem? = null,
    ) : ContextualTranslationEngine {
        override val catalogEntry = knownEngine("contextual")
        override val presentation = presentation(catalogEntry)
        override val maximumInputCodePoints: Int? = null
        override val contextSupport = setOf(TranslationContextElement.PrecedingText)
        override val maximumBatchSegments = 10
        val contexts = mutableListOf<TranslationContext>()

        override suspend fun inspectDevice() = TranslationEngineDeviceAvailability.Available

        override suspend fun inspectLanguageSupport() =
            TranslationLanguageSupportInspection.Available(TranslationLanguageSupport.AnyLanguage)

        override suspend fun prepare(route: ResolvedTranslationRoute): TranslationEnginePreparation =
            TranslationEnginePreparation.Ready(FakeReady)

        override suspend fun revalidate(ready: ReadyTranslationEngineRequest): TranslationEnginePreparation =
            TranslationEnginePreparation.Ready(ready)

        override suspend fun translate(
            ready: ReadyTranslationEngineRequest,
            segments: List<String>,
            context: TranslationContext,
        ): TranslationEngineBatchExecution {
            contexts += context
            failure?.let { return TranslationEngineBatchExecution.Failed(it) }
            return TranslationEngineBatchExecution.Success(answer(segments))
        }
    }

    private data object FakeReady : ReadyTranslationEngineRequest

    private companion object {
        val ENGINE_ID = TranslationEngineId("fake")
        val PROVIDER_ID = TranslationProviderId("fake")
        val ENGLISH = LanguageTag.require("en")
        val SPANISH = LanguageTag.require("es")
        val PRESENTATION = TranslationProviderPresentation(
            providerId = PROVIDER_ID,
            providerName = "Fake provider",
            engineName = "Fake engine",
            invocationPolicy = TranslationInvocationPolicy.Immediate,
        )
        val FAKE_ARTWORK = TranslationEngineArtwork.Bundled(1)
        val FAKE_DETAILS = TranslationEngineDetails(
            description = MR.strings.libretranslate_server_description,
            processingLocation = MR.strings.libretranslate_server_processing,
            privacyDescription = MR.strings.libretranslate_server_privacy,
        )
        val KNOWN_ENGINE = KnownTranslationEngine(
            id = ENGINE_ID,
            providerId = PROVIDER_ID,
            providerName = "Fake provider",
            engineName = "Fake engine",
            buildAvailability = TranslationEngineBuildAvailability.Included,
            artwork = FAKE_ARTWORK,
            details = FAKE_DETAILS,
        )

        fun knownEngine(id: String) = KnownTranslationEngine(
            id = TranslationEngineId(id),
            providerId = TranslationProviderId(id),
            providerName = id,
            engineName = id,
            buildAvailability = TranslationEngineBuildAvailability.Included,
            artwork = FAKE_ARTWORK,
            details = FAKE_DETAILS,
        )

        fun presentation(engine: KnownTranslationEngine) = TranslationProviderPresentation(
            providerId = engine.providerId,
            providerName = engine.providerName,
            engineName = engine.engineName,
            invocationPolicy = TranslationInvocationPolicy.Immediate,
        )
    }
}
