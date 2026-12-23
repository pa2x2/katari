package app.katari.entry.interactions.manga.reader.text.session

import android.graphics.Color
import app.katari.core.platform.network.NetworkState
import app.katari.entry.interactions.manga.reader.text.translation.MangaPageTranslationIssue
import app.katari.entry.interactions.manga.reader.text.translation.MangaPageTranslator
import app.katari.language.api.tag.LanguageTag
import app.katari.model.image.ImageContentKey
import app.katari.text.recognition.api.host.TextRecognitionPlatformModelsResult
import app.katari.translation.ui.session.language.TranslationLanguageContext
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.toReaderChapter
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.EntryChapter

class MangaReaderTextSessionTest {

    private val recognition = FakeTextRecognition()
    private val translation = FakeTranslation()
    private val pageLanguage = MutableStateFlow<LanguageTag?>(null)
    private val declaredLanguage = MutableStateFlow<LanguageTag?>(JAPANESE)
    private val network = MutableStateFlow(OFFLINE)

    @Test
    fun `a page that leaves the screen before it is recognized is not reported`() = runTest {
        val release = CompletableDeferred<Unit>().also { recognition.release = it }
        val first = FakeSurface(0)
        val second = FakeSurface(1)
        val session = session()
        session.onVisibleSurfaces(listOf(first))
        session.setActive(true)
        runCurrent()
        session.state.value.progress shouldBe MangaReaderTextProgress.Recognizing

        session.onVisibleSurfaces(listOf(second))
        release.complete(Unit)
        runCurrent()

        session.state.value.pages.keys shouldContainExactly setOf(second.page)
        recognition.recognized shouldContainExactly listOf(ImageContentKey("page-1"))
    }

    @Test
    fun `a page recognized before the page read before it is still translated in light of that page`() = runTest {
        val chapter = ReaderChapter(EntryChapter.create().toReaderChapter())
        val first = FakeSurface(0, chapter)
        val second = FakeSurface(1, chapter)
        recognition.texts = mapOf(
            ImageContentKey("page-0") to listOf("こんにちは"),
            ImageContentKey("page-1") to listOf("さようなら"),
        )
        val firstPage = CompletableDeferred<Unit>().also { recognition.held[ImageContentKey("page-0")] = it }
        val session = session()
        session.setOverlay(true)
        session.onVisibleSurfaces(listOf(first), preloaded = listOf(second))
        session.setActive(true)
        runCurrent()
        recognition.recognized shouldContainExactly listOf(ImageContentKey("page-1"))

        firstPage.complete(Unit)
        runCurrent()

        translation.batches.single { it.segments == listOf("さようなら") }.context.precedingText shouldBe
            listOf("こんにちは")
        session.state.value.overlays.getValue(second.page).single().text shouldBe "さようなら".uppercase()
    }

    @Test
    fun `an engine that broke off goes on where it stopped once the network is back`() = runTest {
        val surface = FakeSurface(0)
        recognition.texts = mapOf(ImageContentKey("page-0") to listOf("a", "b"))
        translation.answers = 1
        val session = session()
        session.setOverlay(true)
        session.onVisibleSurfaces(listOf(surface))
        session.setActive(true)
        runCurrent()
        session.state.value.overlays.getValue(surface.page).map { it.text } shouldBe listOf("A")
        session.state.value.progress shouldBe
            MangaReaderTextProgress.TranslationUnavailable(MangaPageTranslationIssue.EngineFailed(message = null))

        translation.answers = null
        network.value = ONLINE
        runCurrent()

        session.state.value.overlays.getValue(surface.page).map { it.text } shouldBe listOf("A", "B")
        session.state.value.progress shouldBe MangaReaderTextProgress.Ready
        translation.batches.map { it.segments } shouldBe listOf(listOf("a", "b"), listOf("b"))
    }

    private fun TestScope.session(): MangaReaderTextSession {
        val languages = TranslationLanguageContext(defaultTarget = { null }, store = null, scope = backgroundScope)
        return MangaReaderTextSession(
            recognition = recognition,
            modelStore = FakeModelStore(),
            translator = MangaPageTranslator(translation, languages, engineName = { null }),
            installPlatformModels = { _, _ -> TextRecognitionPlatformModelsResult.Installed },
            scope = backgroundScope,
            declaredLanguage = declaredLanguage,
            pageLanguage = pageLanguage,
            network = network,
            sampleBackground = { _, _ -> Color.WHITE },
        )
    }

    private companion object {
        val OFFLINE = NetworkState(hasNetwork = false, isOnline = false, isMetered = false, countsAsWifi = false)
        val ONLINE = NetworkState(hasNetwork = true, isOnline = true, isMetered = false, countsAsWifi = true)
    }
}
