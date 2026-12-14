package app.katari.text.recognition.provider.openmodels.catalog

import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.descriptor.ModelArtifactFile
import app.katari.model.artifacts.api.descriptor.ModelArtifactHosting
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import app.katari.model.artifacts.api.descriptor.ModelArtifactLicense
import app.katari.model.artifacts.api.descriptor.ModelArtifactPreparation
import app.katari.model.builder.preparation.PaddleTextDetectorPreparer
import app.katari.model.builder.preparation.PaddleTextRecognizerPreparer
import app.katari.model.builder.preparation.RtDetrV2Preparer
import app.katari.model.builder.preparation.VisionEncoderDecoderPreparer
import app.katari.text.recognition.provider.openmodels.paddle.PaddleOcrScript

/**
 * The models as their authors publish them, pinned to exact commits, and built into ncnn on the device once
 * downloaded. Sizes and digests come from the Hugging Face metadata of those commits; a different file can never be
 * installed under these revisions.
 */
internal object OpenModelsArtifacts {
    private const val DETECTOR_REPOSITORY = "ogkalu/comic-text-and-bubble-detector"
    private const val DETECTOR_COMMIT = "16e8a622f91fabc6b5b65c96d32d1183f8843546"
    private const val MANGA_OCR_REPOSITORY = "kha-white/manga-ocr-base"
    private const val MANGA_OCR_COMMIT = "aa6573bd10b0d446cbf622e29c3e084914df9741"
    private const val PADDLE_OCR_LINE_DETECTOR_MODEL = "PP-OCRv3_mobile_det"
    private const val PADDLE_OCR_LINE_DETECTOR_COMMIT = "58f4e5b132e34e516486fb0d0266c662feb48ca1"

    val comicTextDetector = descriptor(
        id = "comic-text-and-bubble-detector",
        displayName = "Comic text and bubble detector",
        repository = DETECTOR_REPOSITORY,
        commit = DETECTOR_COMMIT,
        files = mapOf(
            RtDetrV2Preparer.CHECKPOINT to
                PinnedFile(171_543_900, "037930a861e67870eb345be01b28cc70d7e2b7956528e48ee0ebdb0c093df80d"),
            RtDetrV2Preparer.CONFIG to
                PinnedFile(2_320, "b6d707933e12e9593a7025604be1c95add70a6db371fdd1532e8854e2256e072"),
        ),
        preparation = RtDetrV2Preparer.preparation,
    )

    val mangaOcr = descriptor(
        id = "manga-ocr",
        displayName = "Manga OCR",
        repository = MANGA_OCR_REPOSITORY,
        commit = MANGA_OCR_COMMIT,
        files = mapOf(
            VisionEncoderDecoderPreparer.CHECKPOINT to
                PinnedFile(444_135_475, "c63e0bb5b3ff798c5991de18a8e0956c7ee6d1563aca6729029815eda6f5c2eb"),
            VisionEncoderDecoderPreparer.CONFIG to
                PinnedFile(77_546, "8c0e395de8fa699daaac21aee33a4ba9bd1309cfbff03147813d2a025f39f349"),
            VisionEncoderDecoderPreparer.VOCABULARY to
                PinnedFile(24_072, "344fbb6b8bf18c57839e924e2c9365434697e0227fac00b88bb4899b78aa594d"),
        ),
        preparation = VisionEncoderDecoderPreparer.preparation,
    )

    /**
     * PP-OCRv3 mobile text detector, used to split a text region into lines. It stays at v3 although most recognizers
     * are v5: on speech bubbles the v5 mobile detector reads no better and also picks up furigana and artwork, and the
     * v5 server detector is 36 times larger and 25 times slower.
     */
    val paddleOcrLineDetector = descriptor(
        id = "paddleocr-line-detector",
        displayName = "PaddleOCR line detector",
        repository = "$PADDLE_OCR_PUBLISHER/$PADDLE_OCR_LINE_DETECTOR_MODEL",
        commit = PADDLE_OCR_LINE_DETECTOR_COMMIT,
        files = mapOf(
            PaddleTextDetectorPreparer.PROGRAM to
                PinnedFile(221_079, "26c59bd5c5bea8b63efecb9115c35b7eea300081bd8703dc464da4aa19825b98"),
            PaddleTextDetectorPreparer.PARAMETERS to
                PinnedFile(2_377_917, "7e9518c6ab706fe87842a8de1c098f990e67f9212b67c9ef8bc4bca6dc17b91a"),
        ),
        preparation = PaddleTextDetectorPreparer.preparation,
    )

    private val paddleOcrRecognizers: Map<PaddleOcrScript, ModelArtifactDescriptor> =
        PaddleOcrScript.entries.associateWith { script ->
            descriptor(
                id = "paddleocr-${script.key}",
                displayName = "PaddleOCR ${script.displayName}",
                repository = "$PADDLE_OCR_PUBLISHER/${script.model}",
                commit = script.commit,
                files = mapOf(
                    PaddleTextRecognizerPreparer.PROGRAM to script.program,
                    PaddleTextRecognizerPreparer.PARAMETERS to script.parameters,
                    PaddleTextRecognizerPreparer.SETTINGS to script.settings,
                ),
                preparation = PaddleTextRecognizerPreparer.preparation,
            )
        }

    fun paddleOcrRecognizer(script: PaddleOcrScript): ModelArtifactDescriptor = paddleOcrRecognizers.getValue(script)

    private fun descriptor(
        id: String,
        displayName: String,
        repository: String,
        commit: String,
        files: Map<String, PinnedFile>,
        preparation: ModelArtifactPreparation,
    ): ModelArtifactDescriptor {
        val url = "$HUGGING_FACE/$repository"
        return ModelArtifactDescriptor(
            id = ModelArtifactId("open-models.$id"),
            revision = commit,
            displayName = displayName,
            files = files.map { (name, file) ->
                ModelArtifactFile(name, "$url/resolve/$commit/$name", file.sizeBytes, file.sha256)
            },
            license = ModelArtifactLicense("Apache-2.0", url),
            hosting = ModelArtifactHosting.Upstream(url),
            preparation = preparation,
        )
    }

    private const val HUGGING_FACE = "https://huggingface.co"
    private const val PADDLE_OCR_PUBLISHER = "PaddlePaddle"
}

internal class PinnedFile(val sizeBytes: Long, val sha256: String)
