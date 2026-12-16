package app.katari.text.recognition.ui.models

import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import app.katari.text.recognition.api.configuration.TextRecognitionConfiguration
import app.katari.text.recognition.api.configuration.TextRecognitionPipelineResolution
import app.katari.text.recognition.api.host.TextRecognitionHostActions

/** The languages a configuration reads with each model. */
data class TextRecognitionModelLanguages(
    /** Languages the configuration reads with each model, in catalog order. */
    val languages: Map<ModelArtifactId, List<LanguageTag>>,
    /** How many languages the configuration can read at all. */
    val readableLanguages: Int,
)

/** The languages [configuration] reads with each model this build's text recognition catalog can ask for. */
fun TextRecognitionHostActions.modelLanguages(
    configuration: TextRecognitionConfiguration,
): TextRecognitionModelLanguages {
    val languages = linkedMapOf<ModelArtifactId, MutableList<LanguageTag>>()
    var readable = 0
    supportedLanguages.forEach { language ->
        val resolved = resolve(configuration, language) as? TextRecognitionPipelineResolution.Resolved
            ?: return@forEach
        readable += 1
        models(resolved.pipeline, language).forEach { model ->
            languages.getOrPut(model.id, ::mutableListOf) += language
        }
    }
    return TextRecognitionModelLanguages(languages = languages, readableLanguages = readable)
}

/** Every model some pipeline of this build can need, whether or not a configuration uses it. */
fun TextRecognitionHostActions.knownModels(): Set<ModelArtifactId> = supportedLanguages
    .flatMap { language ->
        (presets(language).map { it.pipeline } + pipelines(language)).flatMap { models(it, language) }
    }
    .mapTo(mutableSetOf()) { it.id }
