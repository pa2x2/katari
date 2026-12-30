package app.katari.text.recognition.provider.mlkit.catalog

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
import dev.icerock.moko.resources.desc.Raw
import dev.icerock.moko.resources.desc.ResourceFormatted
import dev.icerock.moko.resources.desc.StringDesc
import tachiyomi.i18n.*

/**
 * ML Kit's catalog entries. Builds without Google Play services list the provider as not included, so they keep
 * this catalog free of Google libraries.
 */
object MlKitTextRecognitionCatalog {
    fun provider(buildAvailability: TextRecognitionBuildAvailability) = KnownTextRecognitionProvider(
        id = TextRecognitionProviderId("mlkit"),
        name = StringDesc.Raw(ML_KIT),
        description = PlatformStrings.ml_kit_description,
        processingLocation = MR.strings.text_recognition_on_this_device,
        buildAvailability = buildAvailability,
        documentationUrl = "https://developers.google.com/ml-kit/vision/text-recognition/v2",
        bestFor = PlatformStrings.ml_kit_best_for,
    )

    val recognizer = KnownTextRecognitionComponent(
        id = TextRecognitionComponentId("mlkit.recognizer"),
        provider = TextRecognitionProviderId("mlkit"),
        role = TextRecognitionComponentRole.Recognizer,
        displayName = ML_KIT,
        description = PlatformStrings.ml_kit_recognizer_description,
        languages = MlKitTextRecognitionScript.entries.flatMapTo(linkedSetOf(), MlKitTextRecognitionScript::languages),
        documentationUrl = "https://developers.google.com/ml-kit/vision/text-recognition/v2/languages",
        scripts = MlKitTextRecognitionScript.entries.map { TextRecognitionScript(it.code, it.languages) },
    )

    /** Uses the open models' bubble detector to find the regions ML Kit reads. */
    private val comicTextDetector = TextRecognitionComponentId("open-models.comic-text-and-bubble-detector")

    val presets = listOf(
        TextRecognitionPreset(
            id = TextRecognitionPresetId("mlkit.comics"),
            provider = recognizer.provider,
            displayName = StringDesc.ResourceFormatted(MR.strings.text_recognition_preset_comics, ML_KIT),
            description = StringDesc.ResourceFormatted(MR.strings.text_recognition_preset_description, ML_KIT),
            languages = recognizer.languages,
            pipeline = TextRecognitionPipeline(comicTextDetector, recognizer.id),
        ),
    )

    const val PROVIDER_ORDER = 150
    private const val ML_KIT = "ML Kit"
}
