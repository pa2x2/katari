package app.katari.text.recognition.api.component

import app.katari.language.api.tag.LanguageTag
import app.katari.text.recognition.api.provider.TextRecognitionProviderId
import dev.icerock.moko.resources.StringResource

@JvmInline
value class TextRecognitionComponentId(
    val value: String,
) {
    init {
        require(ID_PATTERN.matches(value)) { "Invalid text recognition component id: '$value'" }
    }

    private companion object {
        val ID_PATTERN = Regex("""[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*""")
    }
}

/** The pipeline stage a component implements. */
enum class TextRecognitionComponentRole {
    /** Locates text regions in an image. */
    Detector,

    /** Reads the text of one cropped region. */
    Recognizer,
}

/**
 * Catalog description of a component of [provider].
 *
 * @property displayName the name its authors gave it.
 * @property languages languages the component can read; empty for language-independent detectors.
 * @property scripts how [languages] share models, for summarizing them by script.
 */
data class KnownTextRecognitionComponent(
    val id: TextRecognitionComponentId,
    val provider: TextRecognitionProviderId,
    val role: TextRecognitionComponentRole,
    val displayName: String,
    val description: StringResource,
    val languages: Set<LanguageTag>,
    val documentationUrl: String? = null,
    val scripts: List<TextRecognitionScript> = emptyList(),
) {
    init {
        require(displayName.isNotBlank())
        require(role == TextRecognitionComponentRole.Detector || languages.isNotEmpty()) {
            "Text recognition component ${id.value} reads text but declares no language"
        }
        require(documentationUrl == null || documentationUrl.isNotBlank())
        require(scripts.all { languages.containsAll(it.languages) }) {
            "Text recognition component ${id.value} groups languages it does not read into scripts"
        }
    }
}

/** Languages a component reads with one model; [code] is the ISO 15924 code of the script they are written in. */
data class TextRecognitionScript(
    val code: String,
    val languages: Set<LanguageTag>,
) {
    init {
        require(languages.isNotEmpty())
    }
}
