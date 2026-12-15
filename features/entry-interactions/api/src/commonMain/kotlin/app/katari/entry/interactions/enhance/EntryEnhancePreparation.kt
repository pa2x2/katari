package app.katari.entry.interactions.enhance

import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId

sealed interface EntryEnhancePreparation {
    data class Ready(val preset: ImageEnhancementPresetId) : EntryEnhancePreparation

    /** The series' upscaling can't run yet, such as while its models aren't downloaded. */
    data object NeedsSetup : EntryEnhancePreparation

    /** The series has upscaling off. */
    data object Off : EntryEnhancePreparation
}
