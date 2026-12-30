package app.katari.text.recognition.ui.settings

import androidx.compose.ui.graphics.ImageBitmap
import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.text.recognition.api.component.TextRecognitionComponentId
import app.katari.text.recognition.api.configuration.TextRecognitionConfiguration
import app.katari.text.recognition.api.provider.KnownTextRecognitionProvider
import app.katari.text.recognition.api.provider.TextRecognitionBuildAvailability
import app.katari.text.recognition.api.result.TextRecognitionResult
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.desc.StringDesc
import kotlin.time.Duration

/** Settings of one profile while they are edited; [draft] is only stored when saved. */
data class TextRecognitionSettingsState(
    val providers: List<KnownTextRecognitionProvider>,
    val languages: List<LanguageTag>,
    val draft: TextRecognitionConfiguration,
    val hasUnsavedProfileChanges: Boolean = false,
    val playgroundLanguage: LanguageTag? = null,
    val playground: TextRecognitionPlaygroundState = TextRecognitionPlaygroundState.Idle,
) {
    /** The engine the draft uses: its choice when this build includes it, otherwise the first included engine. */
    val effectiveProvider: KnownTextRecognitionProvider?
        get() = providers.firstOrNull { it.id == draft.provider && it.isIncluded }
            ?: providers.firstOrNull(KnownTextRecognitionProvider::isIncluded)
}

val KnownTextRecognitionProvider.isIncluded: Boolean
    get() = buildAvailability == TextRecognitionBuildAvailability.Included

/** Trying the draft configuration on an image the user picked. */
sealed interface TextRecognitionPlaygroundState {
    data object Idle : TextRecognitionPlaygroundState

    data class Running(val image: ImageBitmap) : TextRecognitionPlaygroundState

    /** The draft needs [models] for the image's language; they download only after approval. */
    data class ModelsRequired(
        val image: ImageBitmap,
        val models: List<ModelArtifactDescriptor>,
    ) : TextRecognitionPlaygroundState

    /** The draft's engine needs data the platform downloads; [installing] is set while it downloads. */
    data class PlatformModelsRequired(
        val image: ImageBitmap,
        val component: TextRecognitionComponentId,
        val language: LanguageTag,
        val description: StringResource,
        val approximateSizeBytes: Long?,
        val installing: Boolean = false,
    ) : TextRecognitionPlaygroundState

    /** [duration] is how long preparing and recognizing the image took. */
    data class Recognized(
        val image: ImageBitmap,
        val result: TextRecognitionResult,
        val duration: Duration,
    ) : TextRecognitionPlaygroundState

    /** The draft cannot read the language: no engine reads it, or an override is unusable. */
    data class Unsupported(val image: ImageBitmap, val language: LanguageTag) : TextRecognitionPlaygroundState

    /** [explanation] is null when there is nothing to say beyond that it failed. */
    data class Failed(val image: ImageBitmap, val explanation: StringDesc? = null) : TextRecognitionPlaygroundState
}
