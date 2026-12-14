package app.katari.image.enhancement.api.preparation

import app.katari.image.enhancement.api.preset.ImageEnhancementPreset
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.provider.ImageEnhancementDisclosure
import app.katari.image.enhancement.api.provider.ImageEnhancementProviderId
import app.katari.image.enhancement.api.step.ImageEnhancementStepId
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor

/** Opaque, process-local execution authority returned only by [app.katari.image.enhancement.api.ImageEnhancementFeature.prepare]. */
interface ReadyImageEnhancement

sealed interface ImageEnhancementPreparation {
    data class Ready(
        val enhancement: ReadyImageEnhancement,
        val preset: ImageEnhancementPreset,
    ) : ImageEnhancementPreparation

    /** The image is already as large as it is shown, so enhancing it would not show more. */
    data object NotNeeded : ImageEnhancementPreparation

    /** This build has no such preset, or not every step it names. */
    data class PresetUnavailable(
        val preset: ImageEnhancementPresetId,
    ) : ImageEnhancementRequirement

    /** The preset needs models that are not installed. They are downloaded only after the user approves. */
    data class ModelsRequired(
        val preset: ImageEnhancementPreset,
        val models: List<ModelArtifactDescriptor>,
    ) : ImageEnhancementRequirement {
        init {
            require(models.isNotEmpty())
        }
    }

    /** The provider needs setting up first, such as a server address or an API key. */
    data class ConfigurationRequired(
        val provider: ImageEnhancementProviderId,
        val reason: String,
    ) : ImageEnhancementRequirement {
        init {
            require(reason.isNotBlank())
        }
    }

    /** The user must accept [disclosure] before images leave the device. */
    data class DisclosureRequired(
        val disclosure: ImageEnhancementDisclosure,
    ) : ImageEnhancementRequirement

    data class StepUnavailable(
        val step: ImageEnhancementStepId,
        val reason: String,
    ) : ImageEnhancementRequirement {
        init {
            require(reason.isNotBlank())
        }
    }
}

/** A prerequisite the user must resolve before the image can be enhanced. */
sealed interface ImageEnhancementRequirement : ImageEnhancementPreparation
