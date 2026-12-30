package app.katari.text.recognition.api.provider

import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.desc.StringDesc

@JvmInline
value class TextRecognitionProviderId(
    val value: String,
) {
    init {
        require(ID_PATTERN.matches(value)) { "Invalid text recognition provider id: '$value'" }
    }

    private companion object {
        val ID_PATTERN = Regex("""[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*""")
    }
}

/**
 * A recognition engine the profile can choose: the owner of a set of components and the presets that combine them.
 * A provider stays in the catalog of builds that exclude it, so hosts can explain why it cannot be chosen.
 *
 * @property bestFor the pages the engine reads best, to tell engines apart at a glance.
 */
data class KnownTextRecognitionProvider(
    val id: TextRecognitionProviderId,
    val name: StringDesc,
    val description: StringResource,
    val processingLocation: StringResource,
    val buildAvailability: TextRecognitionBuildAvailability,
    val documentationUrl: String? = null,
    val bestFor: StringResource? = null,
) {
    init {
        require(documentationUrl == null || documentationUrl.isNotBlank())
    }
}

sealed interface TextRecognitionBuildAvailability {
    data object Included : TextRecognitionBuildAvailability

    data class NotIncluded(
        val reason: StringResource,
    ) : TextRecognitionBuildAvailability
}
