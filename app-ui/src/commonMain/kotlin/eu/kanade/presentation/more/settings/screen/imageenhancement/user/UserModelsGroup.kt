package eu.kanade.presentation.more.settings.screen.imageenhancement.user

import androidx.compose.runtime.Composable
import app.katari.image.enhancement.api.user.UserUpscaler
import app.katari.image.enhancement.api.user.UserUpscalerAdding
import app.katari.model.artifacts.ui.state.formatModelArtifactSize
import app.katari.presentation.kit.progress.LoadingIndicator
import eu.kanade.presentation.more.settings.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The upscaling models the user added, those being prepared, and the row that adds one. Settings search builds it
 * with no models and no actions.
 */
@Composable
internal fun userModelsGroup(
    models: List<UserUpscaler> = emptyList(),
    adding: List<UserUpscalerAdding> = emptyList(),
    onOpen: (UserUpscaler) -> Unit = {},
    onAdd: (() -> Unit)? = null,
): Preference.PreferenceGroup = Preference.PreferenceGroup(
    title = stringResource(MR.strings.image_enhancement_your_models),
    preferenceItems = models.map { model ->
        Preference.PreferenceItem.TextPreference(
            title = model.description.name,
            subtitle = userModelFacts(model),
            onClick = { onOpen(model) },
        )
    } + adding.filter { it.failure == null }.map { file ->
        Preference.PreferenceItem.TextPreference(
            title = file.fileName,
            subtitle = stringResource(MR.strings.model_artifacts_state_preparing),
            widget = { LoadingIndicator() },
        )
    } + Preference.PreferenceItem.TextPreference(
        title = stringResource(MR.strings.image_enhancement_add_model),
        subtitle = stringResource(MR.strings.image_enhancement_add_model_summary),
        onClick = onAdd,
    ),
)

@Composable
internal fun userModelFacts(model: UserUpscaler): String =
    listOf(model.description.summary, formatModelArtifactSize(model.sizeBytes)).joinToString(" · ")
