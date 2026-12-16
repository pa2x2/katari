package eu.kanade.presentation.more.settings.screen.textrecognition.models

import androidx.compose.runtime.Composable
import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import app.katari.model.artifacts.ui.usage.ModelArtifactUse
import app.katari.model.artifacts.ui.usage.ModelArtifactUser
import app.katari.text.recognition.api.host.TextRecognitionHostActions
import app.katari.text.recognition.ui.language.shortDisplayNames
import app.katari.text.recognition.ui.models.knownModels
import app.katari.text.recognition.ui.models.modelLanguages
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Text recognition's models: those of every pipeline it can read with, in use for the languages the profile reads. */
@Inject
@ContributesIntoSet(AppScope::class)
class TextRecognitionModelUser(
    private val hostActions: TextRecognitionHostActions,
) : ModelArtifactUser {
    override val knownModels: Set<ModelArtifactId> by lazy { hostActions.knownModels() }

    override fun observeUses(): Flow<Map<ModelArtifactId, ModelArtifactUse>> =
        hostActions.observeConfiguration().map { configuration ->
            val usage = hostActions.modelLanguages(configuration)
            usage.languages.mapValues { (_, languages) ->
                LanguagesUse(languages, everyLanguage = languages.size == usage.readableLanguages)
            }
        }

    private class LanguagesUse(
        private val languages: List<LanguageTag>,
        private val everyLanguage: Boolean,
    ) : ModelArtifactUse {
        @Composable
        override fun label(): String = if (everyLanguage) {
            stringResource(MR.strings.text_recognition_models_used_for_every_language)
        } else {
            stringResource(MR.strings.text_recognition_models_used_for, languages.shortDisplayNames())
        }

        @Composable
        override fun deleteMessage(size: String): String = if (everyLanguage) {
            stringResource(MR.strings.text_recognition_models_delete_message_every_language, size)
        } else {
            stringResource(MR.strings.text_recognition_models_delete_message, languages.shortDisplayNames(), size)
        }
    }
}
