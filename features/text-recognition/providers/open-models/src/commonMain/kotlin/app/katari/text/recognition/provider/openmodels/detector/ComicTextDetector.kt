package app.katari.text.recognition.provider.openmodels.detector

import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.builder.architectures.rtdetr.RtDetrV2Blobs
import app.katari.model.builder.preparation.RtDetrV2Preparer
import app.katari.model.engine.ncnn.NcnnModel
import app.katari.model.engine.nets.NcnnNets
import app.katari.text.recognition.api.image.TextRecognitionBitmap
import app.katari.text.recognition.api.image.readPixels
import app.katari.text.recognition.provider.openmodels.catalog.OpenModelsArtifacts
import app.katari.text.recognition.provider.openmodels.catalog.OpenModelsTextRecognitionCatalog
import app.katari.text.recognition.provider.openmodels.tensor.blue
import app.katari.text.recognition.provider.openmodels.tensor.green
import app.katari.text.recognition.provider.openmodels.tensor.planarTensor
import app.katari.text.recognition.provider.openmodels.tensor.red
import app.katari.text.recognition.spi.component.DetectedTextRegion
import app.katari.text.recognition.spi.component.TextDetector
import app.katari.text.recognition.spi.component.TextRecognitionComponentAvailability
import app.katari.text.recognition.spi.model.TextRecognitionModels

/** RT-DETR v2 detector for speech bubbles and text, reading tiles stretched to a square. */
internal class ComicTextDetector(
    private val nets: NcnnNets,
) : TextDetector {
    override val catalogEntry = OpenModelsTextRecognitionCatalog.comicTextDetector
    override fun models(language: LanguageTag): List<ModelArtifactDescriptor> =
        listOf(OpenModelsArtifacts.comicTextDetector)
    override val inputEdge: Int = RtDetrV2Preparer.INPUT_SIZE
    override val processingRevision: Int = 1

    override suspend fun inspectDevice(language: LanguageTag) = TextRecognitionComponentAvailability.Available

    override suspend fun detect(tile: TextRecognitionBitmap, models: TextRecognitionModels): List<DetectedTextRegion> {
        val installed = models[OpenModelsArtifacts.comicTextDetector]
        val model = NcnnModel(
            graph = installed.file(RtDetrV2Preparer.GRAPH),
            weights = installed.file(RtDetrV2Preparer.WEIGHTS),
            halfPrecision = true,
        )
        val image = tile.readPixels()
        val pixels = planarTensor(image, INPUT_EDGE, INPUT_EDGE) { pixel, channel ->
            when (channel) {
                0 -> pixel.red()
                1 -> pixel.green()
                else -> pixel.blue()
            } / 255f
        }
        return nets.lease(NET_SLOT, model).use { detector ->
            detector.net.extract { extractor ->
                extractor.input(RtDetrV2Blobs.IMAGE, pixels, intArrayOf(3, INPUT_EDGE, INPUT_EDGE))
                decodeDetections(
                    logits = extractor.extract(RtDetrV2Blobs.CLASS_LOGITS).use { it.floats() },
                    boxes = extractor.extract(RtDetrV2Blobs.BOXES).use { it.floats() },
                    width = image.width,
                    height = image.height,
                )
            }
        }
    }

    private companion object {
        const val INPUT_EDGE = RtDetrV2Preparer.INPUT_SIZE
        const val NET_SLOT = "comic-text-detector"
    }
}
