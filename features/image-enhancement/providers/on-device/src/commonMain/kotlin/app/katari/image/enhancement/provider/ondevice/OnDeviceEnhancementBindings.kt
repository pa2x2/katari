package app.katari.image.enhancement.provider.ondevice

import app.katari.image.enhancement.provider.ondevice.catalog.OnDeviceEnhancementArtifacts
import app.katari.image.enhancement.provider.ondevice.catalog.OnDeviceEnhancementCatalog
import app.katari.image.enhancement.provider.ondevice.upscaler.NcnnUpscalerStep
import app.katari.image.enhancement.spi.contribution.ImageEnhancementProviderContribution
import app.katari.model.builder.preparation.Waifu2xCunetPreparer
import app.katari.model.engine.nets.NcnnNets
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides

@ContributesTo(AppScope::class)
@BindingContainer
object OnDeviceEnhancementBindings {
    @Provides
    @IntoSet
    fun provider(nets: NcnnNets): ImageEnhancementProviderContribution = ImageEnhancementProviderContribution(
        provider = OnDeviceEnhancementCatalog.provider,
        steps = OnDeviceEnhancementCatalog.steps,
        implementations = listOf(
            NcnnUpscalerStep(
                catalogEntry = OnDeviceEnhancementCatalog.waifu2x,
                model = OnDeviceEnhancementArtifacts.waifu2xCunet,
                border = Waifu2xCunetPreparer.FORMAT.border,
                nets = nets,
            ),
            NcnnUpscalerStep(
                catalogEntry = OnDeviceEnhancementCatalog.nomosUni,
                model = OnDeviceEnhancementArtifacts.nomosUniCompact,
                // Nets built from checkpoints keep their input's size up to the scale.
                border = 0,
                nets = nets,
            ),
        ),
        presets = OnDeviceEnhancementCatalog.presets,
    )
}
