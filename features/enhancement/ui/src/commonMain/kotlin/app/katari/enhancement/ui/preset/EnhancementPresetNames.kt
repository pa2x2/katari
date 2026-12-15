package app.katari.enhancement.ui.preset

import androidx.compose.runtime.Composable
import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetChoice
import app.katari.enhancement.api.preset.EnhancementPresetName
import tachiyomi.presentation.core.i18n.stringResource

/** The preset's own name, or its group's followed by its options: "Anime4K · A · Small". */
@Composable
fun EnhancementPreset.displayName(): String = when (val naming = naming) {
    is EnhancementPresetName -> naming.displayName
    is EnhancementPresetChoice ->
        (listOf(stringResource(naming.group.name)) + naming.options.map { stringResource(it.label) })
            .joinToString(" · ")
}

/** The name a list of upscalers gives the preset: its group's, whose rows tell its members apart, or its own. */
@Composable
fun EnhancementPreset.listedName(): String = choice?.let { stringResource(it.group.name) } ?: displayName()

/** What the preset does: its own description, or its group's. */
@Composable
fun EnhancementPreset.description(): String = when (val naming = naming) {
    is EnhancementPresetName -> naming.description
    is EnhancementPresetChoice -> stringResource(naming.group.description)
}
