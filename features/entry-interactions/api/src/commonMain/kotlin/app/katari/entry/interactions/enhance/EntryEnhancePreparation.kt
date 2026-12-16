package app.katari.entry.interactions.enhance

import app.katari.enhancement.api.preset.EnhancementPresetId

sealed interface EntryEnhancePreparation {
    data class Ready(val preset: EnhancementPresetId) : EntryEnhancePreparation

    /** The series' upscaling can't run yet, such as while its models aren't downloaded. */
    data object NeedsSetup : EntryEnhancePreparation

    /** The series has upscaling off. */
    data object Off : EntryEnhancePreparation
}
