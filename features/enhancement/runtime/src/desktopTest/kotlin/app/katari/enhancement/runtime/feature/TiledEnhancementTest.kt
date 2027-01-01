package app.katari.enhancement.runtime.feature

import app.katari.enhancement.api.preparation.ImageEnhancementPreparation
import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.EnhancementPresetName
import app.katari.enhancement.api.preset.ImageSteps
import app.katari.enhancement.api.provider.EnhancementBuildAvailability
import app.katari.enhancement.api.provider.EnhancementProviderId
import app.katari.enhancement.api.provider.KnownEnhancementProvider
import app.katari.enhancement.api.request.ImageEnhancementRequest
import app.katari.enhancement.api.result.ImageEnhancementExecution
import app.katari.enhancement.api.step.ImageEnhancementStepId
import app.katari.enhancement.api.step.KnownImageEnhancementStep
import app.katari.enhancement.runtime.cache.EnhancedImageCache
import app.katari.enhancement.runtime.registry.EnhancementRegistry
import app.katari.enhancement.spi.contribution.EnhancementProviderContribution
import app.katari.enhancement.spi.step.ImageEnhancementStep
import app.katari.enhancement.spi.step.ImageEnhancementStepAvailability
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.api.state.InstalledModelArtifacts
import app.katari.model.image.ArgbPixels
import app.katari.model.image.ImageContentKey
import app.katari.model.image.ImageRect
import app.katari.model.image.ImageSize
import app.katari.model.image.ModelBitmap
import app.katari.model.image.ModelImage
import app.katari.model.image.toModelBitmap
import dev.icerock.moko.resources.desc.Raw
import dev.icerock.moko.resources.desc.StringDesc
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random

class TiledEnhancementTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `chained steps over tiles and bands give what they give on the whole image`() = runTest {
        val source = randomPixels(width = 601, height = 1999)
        val feature = DefaultImageEnhancementFeature(
            MutableStateFlow(EnhancementRegistry(listOf(contribution))),
            NoModels,
            EnhancedImageCache({ directory }, maximumBytes = 1L shl 30),
            Dispatchers.Default,
            Dispatchers.Default,
            ::losslessBand,
        )

        val ready = feature.prepare(ImageEnhancementRequest(PixelsImage(source), PRESET))
            .shouldBeInstanceOf<ImageEnhancementPreparation.Ready>()
        val enhanced = feature.enhance(ready.enhancement, kept = null, onScreen = { true })
            .shouldBeInstanceOf<ImageEnhancementExecution.Success>().image

        // The chain needs 3 + ceil(5 / 2) = 6 source pixels around each tile and leaves (6 - 3) * 2 - 5 = 1 to crop.
        val whole = source.extendedBy(6).neighbourhood(UPSCALE.margin, 2).neighbourhood(FILTER.margin, 1)
        val expected = whole.croppedBy(1)

        enhanced.bands.size shouldBe 2
        val actual = IntArray(expected.values.size)
        enhanced.bands.forEach { band ->
            val png = band.open().use { ImageIO.read(it) }
            png.getRGB(0, 0, png.width, png.height, actual, band.top * png.width, png.width)
        }
        (enhanced.size.width to enhanced.size.height) shouldBe (expected.width to expected.height)
        actual.indices.firstOrNull { actual[it] != expected.values[it] }?.let { index ->
            "first differing pixel at ${index % expected.width},${index / expected.width}"
        } shouldBe null
    }

    private class NeighbourhoodStep(
        override val catalogEntry: KnownImageEnhancementStep,
        override val margin: Int,
    ) : ImageEnhancementStep {
        override val models: List<ModelArtifactDescriptor> = emptyList()

        override suspend fun inspectDevice() = ImageEnhancementStepAvailability.Available

        override suspend fun enhance(tile: ArgbPixels, models: InstalledModelArtifacts) =
            tile.neighbourhood(margin, catalogEntry.scale)
    }

    private class PixelsImage(private val pixels: ArgbPixels) : ModelImage {
        override val key = ImageContentKey("tiled")
        override val size = ImageSize(pixels.width, pixels.height)

        override suspend fun decodeRegion(region: ImageRect, sampleSize: Int): ModelBitmap {
            val width = region.width / sampleSize
            val height = region.height / sampleSize
            val values = IntArray(width * height) { index ->
                val left = region.left + index % width * sampleSize
                val top = region.top + index / width * sampleSize
                averageBlock(left, top, sampleSize)
            }
            return ArgbPixels(width, height, values).toModelBitmap()
        }

        private fun averageBlock(left: Int, top: Int, side: Int): Int {
            var red = 0
            var green = 0
            var blue = 0
            for (y in top until top + side) {
                for (x in left until left + side) {
                    val pixel = pixels[x, y]
                    red += (pixel shr 16) and 0xFF
                    green += (pixel shr 8) and 0xFF
                    blue += pixel and 0xFF
                }
            }
            val count = side * side
            return opaque(red / count, green / count, blue / count)
        }
    }

    private object NoModels : ModelArtifactStore {
        override fun observe(descriptor: ModelArtifactDescriptor) = error("The steps use no models")
        override suspend fun installed(descriptor: ModelArtifactDescriptor) = error("The steps use no models")
        override fun download(approval: ModelArtifactDownloadApproval) = error("The steps use no models")
        override fun cancel(artifact: ModelArtifactDescriptor) = error("The steps use no models")
        override suspend fun delete(artifact: ModelArtifactId) = error("The steps use no models")
        override fun observeStored() = error("The steps use no models")
    }

    private companion object {
        val PROVIDER = EnhancementProviderId("test")
        val PRESET = EnhancementPresetId("test.chain")
        val UPSCALE = NeighbourhoodStep(step("test.upscale", scale = 2), margin = 3)
        val FILTER = NeighbourhoodStep(step("test.filter", scale = 1), margin = 5)
        val contribution = EnhancementProviderContribution(
            provider = KnownEnhancementProvider(
                PROVIDER,
                StringDesc.Raw("Test"),
                EnhancementBuildAvailability.Included,
            ),
            steps = listOf(UPSCALE.catalogEntry, FILTER.catalogEntry),
            implementations = listOf(UPSCALE, FILTER),
            presets = listOf(
                EnhancementPreset(
                    PRESET,
                    PROVIDER,
                    EnhancementPresetName(StringDesc.Raw("Chain"), StringDesc.Raw("Upscale, then filter")),
                    ImageSteps(
                        grey = listOf(UPSCALE.catalogEntry.id, FILTER.catalogEntry.id),
                        colour = listOf(UPSCALE.catalogEntry.id, FILTER.catalogEntry.id),
                    ),
                ),
            ),
        )

        // Kept bands are lossy, which would hide a tile placed a pixel off
        fun losslessBand(width: Int, height: Int, argb: IntArray): ByteArray {
            val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
            image.setRGB(0, 0, width, height, argb, 0, width)
            return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
        }

        fun step(id: String, scale: Int) =
            KnownImageEnhancementStep(ImageEnhancementStepId(id), PROVIDER, scale)

        fun randomPixels(width: Int, height: Int): ArgbPixels {
            val random = Random(7)
            return ArgbPixels(width, height, IntArray(width * height) { random.nextInt() or OPAQUE })
        }

        /**
         * Each pixel mixed with the pixels [margin] away on all four sides, then spread over [scale]×[scale] pixels
         * that differ by position, so a tile placed or cropped one pixel off shows.
         */
        fun ArgbPixels.neighbourhood(margin: Int, scale: Int): ArgbPixels {
            val innerWidth = width - 2 * margin
            val innerHeight = height - 2 * margin
            val outputWidth = innerWidth * scale
            val values = IntArray(outputWidth * innerHeight * scale) { index ->
                val outX = index % outputWidth
                val outY = index / outputWidth
                val x = outX / scale + margin
                val y = outY / scale + margin
                val position = (outX % scale) * 17 + (outY % scale) * 29
                channels { shift ->
                    fun at(px: Int, py: Int) = (this[px, py] shr shift) and 0xFF
                    at(x, y) + 2 * at(x - margin, y) + 3 * at(x + margin, y) + 5 * at(x, y - margin) +
                        7 * at(x, y + margin) + position
                }
            }
            return ArgbPixels(outputWidth, innerHeight * scale, values)
        }

        fun ArgbPixels.extendedBy(side: Int): ArgbPixels {
            val grownWidth = width + 2 * side
            return ArgbPixels(
                grownWidth,
                height + 2 * side,
                IntArray(grownWidth * (height + 2 * side)) { index ->
                    this[
                        (index % grownWidth - side).coerceIn(0, width - 1), (index / grownWidth - side).coerceIn(
                            0,
                            height - 1,
                        ),
                    ]
                },
            )
        }

        fun ArgbPixels.croppedBy(side: Int): ArgbPixels {
            val innerWidth = width - 2 * side
            return ArgbPixels(
                innerWidth,
                height - 2 * side,
                IntArray(innerWidth * (height - 2 * side)) { index ->
                    this[
                        index % innerWidth + side, index / innerWidth +
                            side,
                    ]
                },
            )
        }

        fun channels(value: (shift: Int) -> Int) = opaque(value(16) and 0xFF, value(8) and 0xFF, value(0) and 0xFF)

        fun opaque(red: Int, green: Int, blue: Int) = OPAQUE or (red shl 16) or (green shl 8) or blue

        const val OPAQUE = 0xFF shl 24
    }
}
