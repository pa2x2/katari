package app.katari.entry.translation.ui.setup.sheet

import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.text.recognition.api.preparation.TextRecognitionPreparation
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.preparation.TranslationPreparation

/** What the setup sheet does about something missing. */
internal sealed interface EntryTranslateFix {
    /** Completed in a dialog or picker over the sheet. */
    sealed interface InDialog : EntryTranslateFix

    /** Acts at once, or leaves for another screen; the sheet prepares again when the person returns. */
    sealed interface Direct : EntryTranslateFix

    data class ChoosePageLanguage(val languages: List<LanguageTag>) : InDialog

    data object ChooseTargetLanguage : InDialog

    data object ChooseEngine : InDialog

    data class DownloadRecognitionModels(val models: List<ModelArtifactDescriptor>) : InDialog

    data class InstallPlatformModels(val models: TextRecognitionPreparation.PlatformModelsRequired) : InDialog

    data class AcceptDisclosure(val disclosure: TranslationPreparation.ProviderDisclosureRequired) : InDialog

    data class ChoosePipeline(val language: LanguageTag) : Direct

    data class DownloadTranslationModels(val models: TranslationPreparation.ModelDownloadRequired) : Direct

    data class OpenEngineSetup(val engine: TranslationEngineId) : Direct

    data object TryAgain : Direct
}
