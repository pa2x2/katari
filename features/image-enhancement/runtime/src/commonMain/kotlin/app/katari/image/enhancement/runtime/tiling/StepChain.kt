package app.katari.image.enhancement.runtime.tiling

import app.katari.image.enhancement.spi.step.ImageEnhancementStep
import app.katari.model.artifacts.api.state.InstalledModelArtifacts
import app.katari.model.image.ArgbPixels
import app.katari.model.image.cropped

/** A preset's steps for one image, run one after another on each tile. */
internal class StepChain(
    private val steps: List<ImageEnhancementStep>,
) {
    val scale: Int = steps.fold(1) { scale, step -> scale * step.catalogEntry.scale }

    /** Source pixels a tile needs around it, so that every step still gets its own margin after the steps before it. */
    val margin: Int = steps.foldRight(0) { step, after -> step.margin + ceilDiv(after, step.catalogEntry.scale) }

    /** Enhances [tile], which has [margin] pixels around the area wanted, into that area [scale] times as large. */
    suspend fun enhance(tile: ArgbPixels, models: InstalledModelArtifacts): ArgbPixels {
        var pixels = tile
        var left = margin
        for (step in steps) {
            pixels = step.enhance(pixels, models)
            left = (left - step.margin) * step.catalogEntry.scale
        }
        return if (left == 0) pixels else pixels.cropped(left, left, pixels.width - 2 * left, pixels.height - 2 * left)
    }
}

private fun ceilDiv(value: Int, divisor: Int): Int = (value + divisor - 1) / divisor
