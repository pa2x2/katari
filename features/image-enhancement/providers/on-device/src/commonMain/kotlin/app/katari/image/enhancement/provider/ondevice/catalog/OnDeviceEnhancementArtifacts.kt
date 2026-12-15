package app.katari.image.enhancement.provider.ondevice.catalog

import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.descriptor.ModelArtifactFile
import app.katari.model.artifacts.api.descriptor.ModelArtifactHosting
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import app.katari.model.artifacts.api.descriptor.ModelArtifactLicense
import app.katari.model.builder.preparation.UpscalerPreparer
import app.katari.model.builder.preparation.Waifu2xCunetPreparer

/**
 * The models as their authors publish them on GitHub, pinned to a commit or a release, and prepared for ncnn on the
 * device once downloaded. Sizes and digests were taken from those downloads.
 */
internal object OnDeviceEnhancementArtifacts {
    private const val WAIFU2X_REPOSITORY = "https://github.com/nihui/waifu2x-ncnn-vulkan"
    private const val WAIFU2X_COMMIT = "64914665c45893135c9e50c1c296170a121b9f77"
    private const val NOMOS_RELEASE = "2xNomosUni_compact_multijpg"
    private const val NOMOS_RELEASES = "https://github.com/Phhofm/models/releases"

    val waifu2xCunet = ModelArtifactDescriptor(
        id = ModelArtifactId("on-device-enhancement.waifu2x-cunet-x2"),
        revision = WAIFU2X_COMMIT,
        displayName = "waifu2x CUNet ×2",
        files = listOf(
            waifu2xFile(
                Waifu2xCunetPreparer.GRAPH,
                "param",
                7_249,
                "ccc3b2f1c9fad829ecdda40cac8dc853fcddf14917170efba888b256fbf9074a",
            ),
            waifu2xFile(
                Waifu2xCunetPreparer.WEIGHTS,
                "bin",
                2_776_400,
                "862c0e40f3df956ff57bd4d168c85dea5d375b614077fdddd3ac8cfdb9a686da",
            ),
        ),
        license = ModelArtifactLicense("MIT", "https://github.com/nagadomi/waifu2x/blob/master/LICENSE"),
        hosting = ModelArtifactHosting.Upstream(WAIFU2X_REPOSITORY),
        preparation = Waifu2xCunetPreparer.preparation,
    )

    val nomosUniCompact = ModelArtifactDescriptor(
        id = ModelArtifactId("on-device-enhancement.nomosuni-compact-x2"),
        revision = NOMOS_RELEASE,
        displayName = "NomosUni Compact ×2",
        files = listOf(
            ModelArtifactFile(
                name = UpscalerPreparer.CHECKPOINT,
                url = "$NOMOS_RELEASES/download/$NOMOS_RELEASE/$NOMOS_RELEASE.safetensors",
                sizeBytes = 1_205_456,
                sha256 = "ea51bc7aa05c801e42c85aa84007b8bb1dcd3f11d85d5979b26b29e4c8610401",
            ),
        ),
        license = ModelArtifactLicense("CC-BY-4.0, by Philip Hofmann", "https://creativecommons.org/licenses/by/4.0/"),
        hosting = ModelArtifactHosting.Upstream("$NOMOS_RELEASES/tag/$NOMOS_RELEASE"),
        preparation = UpscalerPreparer.preparation,
    )

    private fun waifu2xFile(name: String, extension: String, sizeBytes: Long, sha256: String) = ModelArtifactFile(
        name = name,
        url = "https://raw.githubusercontent.com/nihui/waifu2x-ncnn-vulkan/$WAIFU2X_COMMIT/models/models-cunet/" +
            "noise1_scale2.0x_model.$extension",
        sizeBytes = sizeBytes,
        sha256 = sha256,
    )
}
