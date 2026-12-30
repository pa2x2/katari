package app.katari.text.recognition.spi.component

import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.state.InstalledModelArtifacts
import app.katari.model.image.ImageRect
import app.katari.model.image.ModelBitmap
import app.katari.text.recognition.api.component.KnownTextRecognitionComponent
import app.katari.text.recognition.api.result.TextOrientation
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.desc.StringDesc

/**
 * Internal provider adapter for one pipeline stage. Coordinates exchanged with components are pixels of the bitmap
 * the component received; the runtime maps them back to source-image coordinates.
 */
sealed interface TextRecognitionComponent {
    val catalogEntry: KnownTextRecognitionComponent

    /**
     * Models this component needs to read [language]; every one must be installed before it runs. Language-independent
     * components return the same models for every language.
     */
    fun models(language: LanguageTag): List<ModelArtifactDescriptor>

    /**
     * Revision of the component's own processing. Bump it when a change makes the component read images differently,
     * so results cached from the earlier revision are not reused; model changes are covered by model revisions.
     */
    val processingRevision: Int
        get() = 1

    /** Whether this device can run the component for [language] now. */
    suspend fun inspectDevice(language: LanguageTag): TextRecognitionComponentAvailability

    /**
     * Installs models the platform manages for [language], after the user approved the download reported by
     * [TextRecognitionComponentAvailability.PlatformModelsRequired]. Components without such models never report it.
     */
    suspend fun installPlatformModels(language: LanguageTag): TextRecognitionPlatformModelsInstallation =
        TextRecognitionPlatformModelsInstallation.Failed()
}

sealed interface TextRecognitionComponentAvailability {
    data object Available : TextRecognitionComponentAvailability

    data class Unavailable(
        val reason: StringDesc,
    ) : TextRecognitionComponentAvailability

    /**
     * The platform (for example Google Play services) must download models before the component can read the
     * language; it downloads them only after the user approved it.
     */
    data class PlatformModelsRequired(
        val description: StringResource,
        val approximateSizeBytes: Long? = null,
    ) : TextRecognitionComponentAvailability
}

sealed interface TextRecognitionPlatformModelsInstallation {
    data object Installed : TextRecognitionPlatformModelsInstallation

    /** [reason] is null when there is nothing to say beyond that it failed. */
    data class Failed(
        val reason: StringResource? = null,
    ) : TextRecognitionPlatformModelsInstallation
}

interface TextDetector : TextRecognitionComponent {
    /**
     * Edge length the detector scales its input to. The runtime tiles tall images so that no tile is much longer than
     * it is wide, which keeps text legible after the detector's own resize.
     */
    val inputEdge: Int

    suspend fun detect(tile: ModelBitmap, models: InstalledModelArtifacts): List<DetectedTextRegion>
}

data class DetectedTextRegion(
    val bounds: ImageRect,
    val kind: DetectedTextRegionKind,
    val confidence: Float,
)

enum class DetectedTextRegionKind {
    /** A speech bubble outline; a container for text, not text itself. */
    Bubble,

    /** Text inside a speech bubble. */
    BubbleText,

    /** Text outside speech bubbles, such as narration or sound effects. */
    FreeText,
}

interface TextRecognizer : TextRecognitionComponent {
    /** Edge length the recognizer scales crops to; crops are decoded at least this large when the source allows. */
    val inputEdge: Int

    suspend fun recognize(
        crop: ModelBitmap,
        language: LanguageTag,
        models: InstalledModelArtifacts,
    ): RecognizedCropText?
}

data class RecognizedCropText(
    val text: String,
    val orientation: TextOrientation = TextOrientation.Unknown,
)
