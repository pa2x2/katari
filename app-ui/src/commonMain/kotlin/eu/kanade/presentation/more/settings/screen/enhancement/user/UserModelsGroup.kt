package eu.kanade.presentation.more.settings.screen.enhancement.user

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementWork
import app.katari.enhancement.api.preset.limit
import app.katari.enhancement.api.user.UserUpscaler
import app.katari.enhancement.api.user.UserUpscalerAdding
import app.katari.enhancement.ui.preset.reason
import app.katari.model.artifacts.ui.state.formatModelArtifactSize
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.sync.client.part.DataGroup
import app.katari.sync.ui.choice.DataSyncMark
import eu.kanade.presentation.more.settings.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.reflect.KClass

/**
 * The upscalers the user added whose presets are of the [work] kind, those being prepared, and the row that adds one of
 * either kind. One this device can't run says why instead of its facts, and still opens to be renamed or removed.
 * Settings search builds it with no models and no actions. Not [enabled], the rows are dimmed.
 */
@Composable
internal fun userModelsGroup(
    catalog: EnhancementCatalog,
    work: KClass<out EnhancementWork>,
    models: List<UserUpscaler> = emptyList(),
    adding: List<UserUpscalerAdding> = emptyList(),
    onOpen: (UserUpscaler) -> Unit = {},
    onAdd: (() -> Unit)? = null,
    enabled: Boolean = true,
): Preference.PreferenceGroup {
    val presets = catalog.presets.collectAsState().value.associateBy { it.id }
    return Preference.PreferenceGroup(
        title = stringResource(MR.strings.enhancement_your_upscalers),
        titleSuffix = { DataSyncMark(DataGroup.UPSCALERS) },
        enabled = enabled,
        preferenceItems = models.mapNotNull { model ->
            val preset = presets[model.preset]?.takeIf { work.isInstance(it.work) } ?: return@mapNotNull null
            Preference.PreferenceItem.TextPreference(
                title = model.description.name,
                subtitle = preset.work.limit?.reason() ?: userModelFacts(model),
                onClick = { onOpen(model) },
            )
        } + adding.filter { it.failure == null }.map { file ->
            Preference.PreferenceItem.TextPreference(
                title = file.fileName,
                subtitle = stringResource(MR.strings.model_artifacts_state_preparing),
                widget = { LoadingIndicator() },
            )
        } + Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.enhancement_add_model),
            subtitle = stringResource(MR.strings.enhancement_add_model_summary),
            onClick = onAdd,
        ),
    )
}

@Composable
internal fun userModelFacts(model: UserUpscaler): String =
    listOf(model.description.summary, formatModelArtifactSize(model.sizeBytes)).joinToString(" · ")
