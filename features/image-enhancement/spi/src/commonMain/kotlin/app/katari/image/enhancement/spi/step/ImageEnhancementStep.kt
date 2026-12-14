package app.katari.image.enhancement.spi.step

import app.katari.image.enhancement.api.provider.ImageEnhancementDisclosure
import app.katari.image.enhancement.api.step.KnownImageEnhancementStep
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.state.InstalledModelArtifacts
import app.katari.model.image.ArgbPixels

/**
 * Internal provider adapter for one processing step. The runtime cuts images into tiles, so a step sees one tile at a
 * time, with [margin] pixels of the image around it.
 */
interface ImageEnhancementStep {
    val catalogEntry: KnownImageEnhancementStep

    /** Models this step needs; every one must be installed before it runs. */
    val models: List<ModelArtifactDescriptor>

    /**
     * Revision of the step's own processing. Bump it when a change makes the step produce different pixels, so results
     * stored from the earlier revision are not reused; model changes are covered by model revisions.
     */
    val processingRevision: Int
        get() = 1

    /** Pixels the step reads on each side of a tile to enhance it without seams, and returns no output for. */
    val margin: Int

    /** Whether this device can run the step now. */
    suspend fun inspectDevice(): ImageEnhancementStepAvailability

    /**
     * Enhances [tile] less [margin] on each side, returning it [KnownImageEnhancementStep.scale] times as wide and
     * high.
     */
    suspend fun enhance(tile: ArgbPixels, models: InstalledModelArtifacts): ArgbPixels
}

sealed interface ImageEnhancementStepAvailability {
    data object Available : ImageEnhancementStepAvailability

    data class Unavailable(
        val reason: String,
    ) : ImageEnhancementStepAvailability {
        init {
            require(reason.isNotBlank())
        }
    }

    data class ConfigurationRequired(
        val reason: String,
    ) : ImageEnhancementStepAvailability {
        init {
            require(reason.isNotBlank())
        }
    }

    data class DisclosureRequired(
        val disclosure: ImageEnhancementDisclosure,
    ) : ImageEnhancementStepAvailability
}
