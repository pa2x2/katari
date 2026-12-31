package app.katari.text.recognition.provider.openmodels.catalog

import app.katari.language.api.tag.LanguageTag
import app.katari.text.recognition.api.component.KnownTextRecognitionComponent
import app.katari.text.recognition.api.component.TextRecognitionComponentId
import app.katari.text.recognition.api.component.TextRecognitionComponentRole
import app.katari.text.recognition.api.component.TextRecognitionScript
import app.katari.text.recognition.api.pipeline.TextRecognitionPipeline
import app.katari.text.recognition.api.pipeline.TextRecognitionPreset
import app.katari.text.recognition.api.pipeline.TextRecognitionPresetId
import app.katari.text.recognition.api.provider.KnownTextRecognitionProvider
import app.katari.text.recognition.api.provider.TextRecognitionBuildAvailability
import app.katari.text.recognition.api.provider.TextRecognitionProviderId
import app.katari.text.recognition.provider.openmodels.paddle.PaddleOcrScript
import dev.icerock.moko.resources.desc.Resource
import dev.icerock.moko.resources.desc.ResourceFormatted
import dev.icerock.moko.resources.desc.StringDesc
import tachiyomi.i18n.*

internal object OpenModelsTextRecognitionCatalog {
    private const val MANGA_OCR = "Manga OCR"
    private const val PADDLE_OCR = "PaddleOCR"

    val provider = KnownTextRecognitionProvider(
        id = TextRecognitionProviderId("open-models"),
        name = StringDesc.Resource(MR.strings.on_device_models),
        description = MR.strings.open_models_description,
        processingLocation = MR.strings.text_recognition_on_this_device,
        buildAvailability = TextRecognitionBuildAvailability.Included,
        bestFor = MR.strings.open_models_best_for,
    )

    val comicTextDetector = KnownTextRecognitionComponent(
        id = TextRecognitionComponentId("open-models.comic-text-and-bubble-detector"),
        provider = provider.id,
        role = TextRecognitionComponentRole.Detector,
        displayName = "Comic text and bubble detector",
        description = MR.strings.comic_text_detector_description,
        languages = emptySet(),
        documentationUrl = "https://huggingface.co/ogkalu/comic-text-and-bubble-detector",
    )

    val mangaOcr = KnownTextRecognitionComponent(
        id = TextRecognitionComponentId("open-models.manga-ocr"),
        provider = provider.id,
        role = TextRecognitionComponentRole.Recognizer,
        displayName = MANGA_OCR,
        description = MR.strings.manga_ocr_description,
        languages = setOf(LanguageTag.require("ja")),
        documentationUrl = "https://github.com/kha-white/manga-ocr",
        scripts = listOf(TextRecognitionScript("Jpan", setOf(LanguageTag.require("ja")))),
    )

    val paddleOcr = KnownTextRecognitionComponent(
        id = TextRecognitionComponentId("open-models.paddleocr"),
        provider = provider.id,
        role = TextRecognitionComponentRole.Recognizer,
        displayName = PADDLE_OCR,
        description = MR.strings.paddle_ocr_description,
        languages = PaddleOcrScript.entries.flatMapTo(linkedSetOf(), PaddleOcrScript::languages),
        documentationUrl = "https://github.com/PaddlePaddle/PaddleOCR",
        scripts = PaddleOcrScript.entries.map { TextRecognitionScript(it.code, it.languages) },
    )

    val components = listOf(comicTextDetector, mangaOcr, paddleOcr)

    val presets: List<TextRecognitionPreset> = listOf(
        TextRecognitionPreset(
            id = TextRecognitionPresetId("open-models.japanese-manga"),
            provider = provider.id,
            displayName = StringDesc.Resource(MR.strings.text_recognition_preset_japanese_manga),
            description = StringDesc.ResourceFormatted(MR.strings.text_recognition_preset_description, MANGA_OCR),
            languages = setOf(LanguageTag.require("ja")),
            pipeline = TextRecognitionPipeline(comicTextDetector.id, mangaOcr.id),
        ),
    ) + PaddleOcrScript.entries.map { script ->
        TextRecognitionPreset(
            id = TextRecognitionPresetId("open-models.comics-${script.key}"),
            provider = provider.id,
            displayName = StringDesc.ResourceFormatted(MR.strings.text_recognition_preset_comics, PADDLE_OCR),
            description = StringDesc.ResourceFormatted(MR.strings.text_recognition_preset_description, PADDLE_OCR),
            languages = script.languages,
            pipeline = TextRecognitionPipeline(comicTextDetector.id, paddleOcr.id),
        )
    }
}
