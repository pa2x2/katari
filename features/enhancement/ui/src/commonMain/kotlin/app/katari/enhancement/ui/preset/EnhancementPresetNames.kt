package app.katari.enhancement.ui.preset

import androidx.compose.runtime.Composable
import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetChoice
import app.katari.enhancement.api.preset.EnhancementPresetName
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/** The preset's own name, or its group's followed by its options: "Anime4K · A · Small". */
@Composable
fun EnhancementPreset.displayName(): String = when (val naming = naming) {
    is EnhancementPresetName -> stringResource(naming.displayName)
    is EnhancementPresetChoice ->
        (listOf(stringResource(naming.group.name)) + naming.options.map { stringResource(it.label) })
            .joinToLine()
}

/**
 * What the preset changes from [from]: in the same group, only the options that differ, as "Small" from
 * "Anime4K · A · Medium"; otherwise its [displayName].
 */
@Composable
fun EnhancementPreset.nameFrom(from: EnhancementPreset): String {
    val choice = choice
    val fromChoice = from.choice
    if (choice == null || fromChoice?.group?.id != choice.group.id) return displayName()
    return choice.options.zip(fromChoice.options)
        .filter { (option, before) -> option != before }
        .map { (option, _) -> stringResource(option.label) }
        .joinToLine()
}

/** The name a list of upscalers gives the preset: its group's, whose rows tell its members apart, or its own. */
@Composable
fun EnhancementPreset.listedName(): String = choice?.let { stringResource(it.group.name) } ?: displayName()

/** What the preset does: its own description, or its group's. */
@Composable
fun EnhancementPreset.description(): String = when (val naming = naming) {
    is EnhancementPresetName -> stringResource(naming.description)
    is EnhancementPresetChoice -> stringResource(naming.group.description)
}

/**
 * The presets a list of upscalers offers: each on its own, and each group once, as its member named [selected] when
 * that is chosen, otherwise as the group's first pick.
 */
fun List<EnhancementPreset>.listed(selected: String): List<EnhancementPreset> = mapNotNull { preset ->
    val group = preset.choice?.group ?: return@mapNotNull preset
    if (preset.id != group.firstPick) return@mapNotNull null
    firstOrNull { it.id.value == selected && it.provider == preset.provider && it.choice?.group?.id == group.id }
        ?: preset
}
