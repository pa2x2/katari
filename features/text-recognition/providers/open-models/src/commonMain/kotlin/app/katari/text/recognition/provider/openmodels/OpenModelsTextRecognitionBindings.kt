package app.katari.text.recognition.provider.openmodels

import app.katari.model.engine.nets.NcnnNets
import app.katari.text.recognition.provider.openmodels.catalog.OpenModelsTextRecognitionCatalog
import app.katari.text.recognition.provider.openmodels.detector.ComicTextDetector
import app.katari.text.recognition.provider.openmodels.paddle.PaddleOcrRecognizer
import app.katari.text.recognition.provider.openmodels.recognizer.MangaOcrRecognizer
import app.katari.text.recognition.spi.contribution.TextRecognitionProviderContribution
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides

@ContributesTo(AppScope::class)
@BindingContainer
object OpenModelsTextRecognitionBindings {
    @Provides
    @IntoSet
    fun provider(nets: NcnnNets): TextRecognitionProviderContribution = TextRecognitionProviderContribution(
        provider = OpenModelsTextRecognitionCatalog.provider,
        components = OpenModelsTextRecognitionCatalog.components,
        implementations = listOf(
            ComicTextDetector(nets),
            MangaOcrRecognizer(nets),
            PaddleOcrRecognizer(nets),
        ),
        presets = OpenModelsTextRecognitionCatalog.presets,
        order = PROVIDER_ORDER,
    )

    private const val PROVIDER_ORDER = 100
}
