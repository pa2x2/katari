package app.katari.text.recognition.provider.openmodels.recognizer

import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.builder.architectures.visionencoderdecoder.VisionEncoderDecoderBlobs
import app.katari.model.builder.preparation.VisionEncoderDecoderPreparer
import app.katari.model.engine.ncnn.NcnnCacheAllocator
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
import app.katari.text.recognition.spi.component.RecognizedCropText
import app.katari.text.recognition.spi.component.TextRecognitionComponentAvailability
import app.katari.text.recognition.spi.component.TextRecognizer
import app.katari.text.recognition.spi.model.TextRecognitionModels
import java.io.File

/** Manga OCR vision-encoder/text-decoder, decoded with the beam search its model configuration prescribes. */
internal class MangaOcrRecognizer(
    private val nets: NcnnNets,
) : TextRecognizer {
    override val catalogEntry = OpenModelsTextRecognitionCatalog.mangaOcr
    override fun models(language: LanguageTag): List<ModelArtifactDescriptor> = listOf(OpenModelsArtifacts.mangaOcr)
    override val inputEdge: Int = INPUT_EDGE

    override val processingRevision: Int = 1

    private val search = MangaOcrBeamSearch(MangaOcrVocabulary.START_TOKEN, MangaOcrVocabulary.END_TOKEN)
    private var vocabulary: Pair<File, MangaOcrVocabulary>? = null

    override suspend fun inspectDevice(language: LanguageTag) = TextRecognitionComponentAvailability.Available

    override suspend fun recognize(
        crop: TextRecognitionBitmap,
        language: LanguageTag,
        models: TextRecognitionModels,
    ): RecognizedCropText? {
        val installed = models[OpenModelsArtifacts.mangaOcr]
        val vocabulary = vocabulary(installed.file(VisionEncoderDecoderPreparer.VOCABULARY))

        // The model was trained on grayscale crops stretched to a square and normalized to [-1, 1].
        val pixels = planarTensor(crop.readPixels(), INPUT_EDGE, INPUT_EDGE) { pixel, _ ->
            val luminance = (pixel.red() * 299 + pixel.green() * 587 + pixel.blue() * 114) / 1000f
            luminance / 127.5f - 1f
        }
        val encoderModel = NcnnModel(
            graph = installed.file(VisionEncoderDecoderPreparer.ENCODER_GRAPH),
            weights = installed.file(VisionEncoderDecoderPreparer.ENCODER_WEIGHTS),
            halfPrecision = true,
        )
        val decoderModel = NcnnModel(
            graph = installed.file(VisionEncoderDecoderPreparer.DECODER_GRAPH),
            weights = installed.file(VisionEncoderDecoderPreparer.DECODER_WEIGHTS),
            halfPrecision = true,
        )
        val ids = nets.lease(ENCODER_SLOT, encoderModel).use { encoder ->
            nets.lease(DECODER_SLOT, decoderModel).use { decoder ->
                val encoded = encoder.net.extract { extractor ->
                    extractor.input(VisionEncoderDecoderBlobs.IMAGE, pixels, intArrayOf(3, INPUT_EDGE, INPUT_EDGE))
                    extractor.extract(VisionEncoderDecoderBlobs.ENCODED)
                }
                encoded.use {
                    NcnnCacheAllocator().use { cache ->
                        MangaOcrDecoding(decoder.net, encoded, cache).use { decoding -> search.search(decoding::step) }
                    }
                }
            }
        }
        return vocabulary.decode(ids).takeIf(String::isNotEmpty)?.let(::RecognizedCropText)
    }

    @Synchronized
    private fun vocabulary(file: File): MangaOcrVocabulary {
        vocabulary?.let { (loadedFile, loaded) -> if (loadedFile == file) return loaded }
        return MangaOcrVocabulary.parse(file.readLines().asSequence()).also { vocabulary = file to it }
    }

    private companion object {
        const val INPUT_EDGE = 224
        const val ENCODER_SLOT = "manga-ocr-encoder"
        const val DECODER_SLOT = "manga-ocr-decoder"
    }
}
