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

internal object OpenModelsTextRecognitionCatalog {
    val provider = KnownTextRecognitionProvider(
        id = TextRecognitionProviderId("open-models"),
        name = "On-device models",
        description = "Open models that detect speech bubbles and read their text. Each language downloads its " +
            "models once, after you approve them.",
        processingLocation = "On this device; pages never leave it.",
        buildAvailability = TextRecognitionBuildAvailability.Included,
        bestFor = "Japanese manga, including vertical text and furigana, and comics in many scripts",
    )

    val comicTextDetector = KnownTextRecognitionComponent(
        id = TextRecognitionComponentId("open-models.comic-text-and-bubble-detector"),
        provider = provider.id,
        role = TextRecognitionComponentRole.Detector,
        displayName = "Comic text and bubble detector",
        description = "Finds speech bubbles and text in manga, webtoons, manhua, and western comics.",
        languages = emptySet(),
        documentationUrl = "https://huggingface.co/ogkalu/comic-text-and-bubble-detector",
    )

    val mangaOcr = KnownTextRecognitionComponent(
        id = TextRecognitionComponentId("open-models.manga-ocr"),
        provider = provider.id,
        role = TextRecognitionComponentRole.Recognizer,
        displayName = "Manga OCR",
        description = "Reads Japanese manga text, including vertical text and furigana.",
        languages = setOf(LanguageTag.require("ja")),
        documentationUrl = "https://github.com/kha-white/manga-ocr",
        scripts = listOf(TextRecognitionScript("Japanese", setOf(LanguageTag.require("ja")))),
    )

    val paddleOcr = KnownTextRecognitionComponent(
        id = TextRecognitionComponentId("open-models.paddleocr"),
        provider = provider.id,
        role = TextRecognitionComponentRole.Recognizer,
        displayName = "PaddleOCR",
        description = "Reads printed text line by line in many scripts.",
        languages = PaddleOcrScript.entries.flatMapTo(linkedSetOf(), PaddleOcrScript::languages),
        documentationUrl = "https://github.com/PaddlePaddle/PaddleOCR",
        scripts = PaddleOcrScript.entries.map { TextRecognitionScript(it.displayName, it.languages) },
    )

    val components = listOf(comicTextDetector, mangaOcr, paddleOcr)

    val presets: List<TextRecognitionPreset> = listOf(
        TextRecognitionPreset(
            id = TextRecognitionPresetId("open-models.japanese-manga"),
            provider = provider.id,
            displayName = "Japanese manga",
            description = "Detects speech bubbles and reads them with Manga OCR.",
            languages = setOf(LanguageTag.require("ja")),
            pipeline = TextRecognitionPipeline(comicTextDetector.id, mangaOcr.id),
        ),
    ) + PaddleOcrScript.entries.map { script ->
        TextRecognitionPreset(
            id = TextRecognitionPresetId("open-models.comics-${script.key}"),
            provider = provider.id,
            displayName = "${script.displayName} comics",
            description = "Detects speech bubbles and reads them with PaddleOCR.",
            languages = script.languages,
            pipeline = TextRecognitionPipeline(comicTextDetector.id, paddleOcr.id),
        )
    }
}
