package app.katari.text.recognition.api.pipeline

import app.katari.language.api.tag.LanguageTag
import app.katari.text.recognition.api.component.TextRecognitionComponentId
import app.katari.text.recognition.api.provider.TextRecognitionProviderId
import dev.icerock.moko.resources.desc.StringDesc

/** How text is located and read: a detector finds regions, and a recognizer reads each of them. */
data class TextRecognitionPipeline(
    val detector: TextRecognitionComponentId,
    val recognizer: TextRecognitionComponentId,
) {
    val components: List<TextRecognitionComponentId>
        get() = listOf(detector, recognizer)
}

@JvmInline
value class TextRecognitionPresetId(
    val value: String,
) {
    init {
        require(ID_PATTERN.matches(value)) { "Invalid text recognition preset id: '$value'" }
    }

    private companion object {
        val ID_PATTERN = Regex("""[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*""")
    }
}

/** A named pipeline [provider] recommends for the listed languages. */
data class TextRecognitionPreset(
    val id: TextRecognitionPresetId,
    val provider: TextRecognitionProviderId,
    val displayName: StringDesc,
    val description: StringDesc,
    val languages: Set<LanguageTag>,
    val pipeline: TextRecognitionPipeline,
) {
    init {
        require(languages.isNotEmpty())
    }
}

/** A profile's pipeline choice for one language: a preset, or an explicit override. */
sealed interface TextRecognitionPipelineSelection {
    data class Preset(
        val preset: TextRecognitionPresetId,
    ) : TextRecognitionPipelineSelection

    data class Custom(
        val pipeline: TextRecognitionPipeline,
    ) : TextRecognitionPipelineSelection
}
