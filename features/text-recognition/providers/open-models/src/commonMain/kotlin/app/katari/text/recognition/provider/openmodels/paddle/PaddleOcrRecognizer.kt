package app.katari.text.recognition.provider.openmodels.paddle

import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.builder.converters.paddle.PaddleBlobs
import app.katari.model.builder.preparation.PaddleTextDetectorPreparer
import app.katari.model.builder.preparation.PaddleTextRecognizerPreparer
import app.katari.model.engine.ncnn.NcnnModel
import app.katari.model.engine.nets.NcnnNets
import app.katari.text.recognition.api.image.ArgbPixels
import app.katari.text.recognition.api.image.TextRecognitionBitmap
import app.katari.text.recognition.api.image.readPixels
import app.katari.text.recognition.api.result.TextOrientation
import app.katari.text.recognition.provider.openmodels.catalog.OpenModelsArtifacts
import app.katari.text.recognition.provider.openmodels.catalog.OpenModelsTextRecognitionCatalog
import app.katari.text.recognition.provider.openmodels.paddle.lines.RotatedRectangle
import app.katari.text.recognition.provider.openmodels.paddle.lines.cropLine
import app.katari.text.recognition.provider.openmodels.paddle.lines.detectTextLines
import app.katari.text.recognition.provider.openmodels.paddle.lines.linesInReadingOrder
import app.katari.text.recognition.provider.openmodels.paddle.lines.stackCharacterColumns
import app.katari.text.recognition.provider.openmodels.tensor.blue
import app.katari.text.recognition.provider.openmodels.tensor.green
import app.katari.text.recognition.provider.openmodels.tensor.planarTensor
import app.katari.text.recognition.provider.openmodels.tensor.red
import app.katari.text.recognition.spi.component.RecognizedCropText
import app.katari.text.recognition.spi.component.TextRecognitionComponentAvailability
import app.katari.text.recognition.spi.component.TextRecognizer
import app.katari.text.recognition.spi.model.TextRecognitionModels
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * PaddleOCR reads single lines, so a region is first split into lines with the PP-OCRv3 detector, and each line is
 * read with the recognizer for the language's script. Both stages receive their input as PaddleOCR prepares it:
 * in BGR channel order, and for the recognizer padded to its minimum width.
 */
internal class PaddleOcrRecognizer(
    private val nets: NcnnNets,
) : TextRecognizer {
    override val catalogEntry = OpenModelsTextRecognitionCatalog.paddleOcr

    /** Regions are split into lines at up to the line detector's resolution, so crops arrive unreduced. */
    override val inputEdge: Int = LINE_DETECTOR_MAXIMUM_EDGE

    override val processingRevision: Int = 2

    private val characterLists = mutableMapOf<File, List<String>>()

    override fun models(language: LanguageTag): List<ModelArtifactDescriptor> = listOfNotNull(
        OpenModelsArtifacts.paddleOcrLineDetector,
        PaddleOcrScript.forLanguage(language)?.let(OpenModelsArtifacts::paddleOcrRecognizer),
    )

    override suspend fun inspectDevice(language: LanguageTag) = TextRecognitionComponentAvailability.Available

    override suspend fun recognize(
        crop: TextRecognitionBitmap,
        language: LanguageTag,
        models: TextRecognitionModels,
    ): RecognizedCropText? {
        val script = PaddleOcrScript.forLanguage(language) ?: return null
        val recognizer = models[OpenModelsArtifacts.paddleOcrRecognizer(script)]
        val recognizerModel = NcnnModel(
            graph = recognizer.file(PaddleTextRecognizerPreparer.GRAPH),
            weights = recognizer.file(PaddleTextRecognizerPreparer.WEIGHTS),
            halfPrecision = true,
        )
        val characters = characters(recognizer.file(PaddleTextRecognizerPreparer.CHARACTERS))
        val source = crop.readPixels()
        val lines = detectLines(source, models, script).map { line ->
            // Only scripts printed vertically have tall lines that are columns; elsewhere a tall line is a single
            // tall glyph such as "!", which reads correctly upright.
            ReadableLine(line, vertical = script.vertical && line.height >= line.width * VERTICAL_ASPECT)
        }
        val vertical = lines.count(ReadableLine::vertical) * 2 > lines.size
        val texts = linesInReadingOrder(lines, { it.bounds }, vertical, script.rightToLeft).mapNotNull { line ->
            currentCoroutineContext().ensureActive()
            val image = cropLine(source, line.shape, turnCounterClockwise = line.vertical) ?: return@mapNotNull null
            readLine(image, recognizerModel, characters)
                .takeIf { it.confidence >= MINIMUM_LINE_CONFIDENCE }
                ?.text?.trim()?.takeIf(String::isNotEmpty)
                ?.let { text -> if (script.rightToLeft) rightToLeftReadingOrder(text) else text }
        }
        if (texts.isEmpty()) return null
        return RecognizedCropText(
            text = texts.joinToString(if (script.spaced) " " else ""),
            orientation = if (vertical) TextOrientation.Vertical else TextOrientation.Horizontal,
        )
    }

    /** Line shapes in [crop] pixels. */
    private fun detectLines(
        crop: ArgbPixels,
        models: TextRecognitionModels,
        script: PaddleOcrScript,
    ): List<RotatedRectangle.Quadrilateral> {
        val detector = models[OpenModelsArtifacts.paddleOcrLineDetector]
        val detectorModel = NcnnModel(
            graph = detector.file(PaddleTextDetectorPreparer.GRAPH),
            weights = detector.file(PaddleTextDetectorPreparer.WEIGHTS),
            // Its neck's large values cancel in its head when computed in fp16, and about half of the text vanishes.
            halfPrecision = false,
        )
        val scale = minOf(1f, LINE_DETECTOR_MAXIMUM_EDGE.toFloat() / maxOf(crop.width, crop.height))
        val width = roundToMultiple(crop.width * scale)
        val height = roundToMultiple(crop.height * scale)
        val pixels = planarTensor(crop, width, height) { pixel, channel ->
            when (channel) {
                0 -> (pixel.blue() / 255f - IMAGENET_MEAN[0]) / IMAGENET_STD[0]
                1 -> (pixel.green() / 255f - IMAGENET_MEAN[1]) / IMAGENET_STD[1]
                else -> (pixel.red() / 255f - IMAGENET_MEAN[2]) / IMAGENET_STD[2]
            }
        }
        val probability = nets.lease(LINE_DETECTOR_SLOT, detectorModel).use { lease ->
            lease.net.extract { extractor ->
                extractor.input(PaddleBlobs.INPUT, pixels, intArrayOf(3, height, width))
                extractor.extract(PaddleBlobs.OUTPUT).use { it.floats() }
            }
        }
        val lines = detectTextLines(probability, width, height)
        val scaleX = crop.width.toDouble() / width
        val scaleY = crop.height.toDouble() / height
        return (if (script.vertical) stackCharacterColumns(lines) else lines).map { it.scaled(scaleX, scaleY) }
    }

    private fun readLine(line: ArgbPixels, recognizer: NcnnModel, characters: List<String>): PaddleOcrLineReading {
        val width = ceil(line.width * RECOGNIZER_HEIGHT.toDouble() / line.height).toInt()
            .coerceIn(1, RECOGNIZER_MAXIMUM_WIDTH)
        val tensorWidth = maxOf(width, RECOGNIZER_MINIMUM_WIDTH)
        val pixels = planarTensor(line, width, RECOGNIZER_HEIGHT, tensorWidth) { pixel, channel ->
            when (channel) {
                0 -> pixel.blue()
                1 -> pixel.green()
                else -> pixel.red()
            } / 127.5f - 1f
        }
        return nets.lease(RECOGNIZER_SLOT, recognizer).use { lease ->
            lease.net.extract { extractor ->
                extractor.input(PaddleBlobs.INPUT, pixels, intArrayOf(3, RECOGNIZER_HEIGHT, tensorWidth))
                extractor.extract(PaddleBlobs.OUTPUT).use { output ->
                    val (steps, classes) = output.shape.takeLast(2)
                    decodeCtc(output.floats(), steps, classes, characters)
                }
            }
        }
    }

    @Synchronized
    private fun characters(file: File): List<String> = characterLists.getOrPut(file) { file.readLines() }

    private fun roundToMultiple(value: Float): Int =
        ((value / DETECTOR_STRIDE).roundToInt() * DETECTOR_STRIDE).coerceAtLeast(DETECTOR_STRIDE)

    private class ReadableLine(val shape: RotatedRectangle.Quadrilateral, val vertical: Boolean) {
        val bounds = doubleArrayOf(
            shape.corners.minOf { it.x },
            shape.corners.minOf { it.y },
            shape.corners.maxOf { it.x },
            shape.corners.maxOf { it.y },
        )
    }

    private companion object {
        const val LINE_DETECTOR_SLOT = "paddleocr-line-detector"
        const val RECOGNIZER_SLOT = "paddleocr-recognizer"
        const val LINE_DETECTOR_MAXIMUM_EDGE = 960
        const val DETECTOR_STRIDE = 32
        const val RECOGNIZER_HEIGHT = 48

        /** PaddleOCR pads every line to at least this width, so short lines keep the proportions it was trained on. */
        const val RECOGNIZER_MINIMUM_WIDTH = 320
        const val RECOGNIZER_MAXIMUM_WIDTH = 3200
        const val VERTICAL_ASPECT = 1.5

        /**
         * Lines read with less confidence are artwork the line detector mistook for text, as PaddleOCR's own
         * `drop_score` assumes. Real lettering, even a lone "……", scores well above it.
         */
        const val MINIMUM_LINE_CONFIDENCE = 0.5f

        /** ImageNet's RGB statistics, which PaddleOCR applies position by position to its BGR channels. */
        val IMAGENET_MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
        val IMAGENET_STD = floatArrayOf(0.229f, 0.224f, 0.225f)
    }
}
