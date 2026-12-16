package app.katari.enhancement.api.preparation

import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.provider.EnhancementDisclosure
import app.katari.enhancement.api.provider.EnhancementProviderId
import app.katari.enhancement.api.step.ImageEnhancementStepId
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor

/** Opaque, process-local execution authority returned only by [app.katari.enhancement.api.ImageEnhancementFeature.prepare]. */
interface ReadyImageEnhancement

sealed interface ImageEnhancementPreparation {
    data class Ready(
        val enhancement: ReadyImageEnhancement,
        val preset: EnhancementPreset,
    ) : ImageEnhancementPreparation

    /** The image is already as large as it is shown, so enhancing it would not show more. */
    data object NotNeeded : ImageEnhancementPreparation

    /** This build has no such preset, or not every step it names. */
    data class PresetUnavailable(
        val preset: EnhancementPresetId,
    ) : ImageEnhancementRequirement

    /** The preset needs models that are not installed. They are downloaded only after the user approves. */
    data class ModelsRequired(
        val preset: EnhancementPreset,
        val models: List<ModelArtifactDescriptor>,
    ) : ImageEnhancementRequirement {
        init {
            require(models.isNotEmpty())
        }
    }

    /** The provider needs setting up first, such as a server address or an API key. */
    data class ConfigurationRequired(
        val provider: EnhancementProviderId,
        val reason: String,
    ) : ImageEnhancementRequirement {
        init {
            require(reason.isNotBlank())
        }
    }

    /** The user must accept [disclosure] before images leave the device. */
    data class DisclosureRequired(
        val disclosure: EnhancementDisclosure,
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
