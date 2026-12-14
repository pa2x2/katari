package eu.kanade.presentation.more.settings.screen.models

import androidx.compose.runtime.Composable
import eu.kanade.presentation.more.settings.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The rows every feature that runs on-device models shows on its settings page: where models run on this device, and
 * the models downloaded. Settings search builds it without summaries or actions.
 */
@Composable
internal fun onDeviceModelsGroup(
    compute: String? = null,
    storage: String? = null,
    onChooseCompute: (() -> Unit)? = null,
    onOpenModels: (() -> Unit)? = null,
): Preference.PreferenceGroup = Preference.PreferenceGroup(
    title = stringResource(MR.strings.on_device_models),
    preferenceItems = listOf(
        Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.model_compute_title),
            subtitle = compute,
            onClick = onChooseCompute,
        ),
        Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.model_artifacts_title),
            subtitle = storage,
            opensPage = true,
            onClick = onOpenModels,
        ),
    ),
)
