package app.katari.enhancement.provider.anime4k.catalog

import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.descriptor.ModelArtifactFile
import app.katari.model.artifacts.api.descriptor.ModelArtifactHosting
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import app.katari.model.artifacts.api.descriptor.ModelArtifactLicense

/**
 * The shader files every mode and strength runs, as Anime4K 4.0.1 publishes them, in one download so changing either
 * never asks for another. Sizes and digests were taken from those files.
 */
internal object Anime4KArtifacts {
    private const val REPOSITORY = "https://github.com/bloc97/Anime4K"
    private const val COMMIT = "4029bf701ecaa15f163cdc49cffe5501c1acf410"

    val shaders = ModelArtifactDescriptor(
        id = ModelArtifactId("anime4k.shaders"),
        revision = COMMIT,
        displayName = "Anime4K 4.0.1",
        files = listOf(
            shaderFile(
                "Upscale",
                "Anime4K_AutoDownscalePre_x2.glsl",
                1_560,
                "8c58291740146bd766a4d73f132775a797fe80f7d07919b5d767e27a5dc85656",
            ),
            shaderFile(
                "Upscale",
                "Anime4K_AutoDownscalePre_x4.glsl",
                1_568,
                "5af62d8cd844916dc1126613e13bad3beab195787f93a71200b47c6ec78f2e41",
            ),
            shaderFile(
                "Restore",
                "Anime4K_Clamp_Highlights.glsl",
                2_795,
                "a2a9bf7fbc1d75d09660ca2e701e4d7fb0cf5457b94da47e1825032fa2b3671a",
            ),
            shaderFile(
                "Restore",
                "Anime4K_Restore_CNN_L.glsl",
                69_921,
                "d6efe215e6ee8af1ec560478a91afc1df83fac4ba43b2c806ee61ca2267ed674",
            ),
            shaderFile(
                "Restore",
                "Anime4K_Restore_CNN_M.glsl",
                35_916,
                "67ea3ed26539e8de3b7d307688535d2ff17e8d147e11dda0247da7770dbecf41",
            ),
            shaderFile(
                "Restore",
                "Anime4K_Restore_CNN_S.glsl",
                17_136,
                "97c24dc370ab300c108bfaa09db7f175aeff343674842c299cf3940a3d330427",
            ),
            shaderFile(
                "Restore",
                "Anime4K_Restore_CNN_Soft_L.glsl",
                70_020,
                "8f2a5c73b526c6e4c67bce0366f7dcd7410bfa4a31e718240d86f53660788e63",
            ),
            shaderFile(
                "Restore",
                "Anime4K_Restore_CNN_Soft_M.glsl",
                36_016,
                "a78a2c76898e08e09e442a9628c64208c26e8e15789649b8755223f009794c02",
            ),
            shaderFile(
                "Restore",
                "Anime4K_Restore_CNN_Soft_S.glsl",
                17_198,
                "9f6867f2ef42786729522d86fe24147cb4ea145418e3974df70496acf52dc392",
            ),
            shaderFile(
                "Restore",
                "Anime4K_Restore_CNN_Soft_UL.glsl",
                308_873,
                "41d71cad7b2f3af9086852fca70046f763272d2cb49dd83de9647d942866cac8",
            ),
            shaderFile(
                "Restore",
                "Anime4K_Restore_CNN_Soft_VL.glsl",
                144_204,
                "094334b0e20c1a201fe4941c7c68de72451e5aee9efb5524d7fb82b12dca64b9",
            ),
            shaderFile(
                "Restore",
                "Anime4K_Restore_CNN_UL.glsl",
                308_660,
                "81ec48ff700108c8e1571ed82d4527006ee200c05e94f8b7f836c02179169b40",
            ),
            shaderFile(
                "Restore",
                "Anime4K_Restore_CNN_VL.glsl",
                144_075,
                "35036722733305cd4d4e57660b883bbe2569ba2914033c254327107d7b77e35e",
            ),
            shaderFile(
                "Upscale",
                "Anime4K_Upscale_CNN_x2_L.glsl",
                73_443,
                "db1fedf7be82f6fd9034e6bf39b64daf2b7576988bb584ec38f24f5236b1cd97",
            ),
            shaderFile(
                "Upscale",
                "Anime4K_Upscale_CNN_x2_M.glsl",
                37_685,
                "716e02098a68f0d648761f2b96b4dd139e1cb09b174bb369fca3aa34328fff7e",
            ),
            shaderFile(
                "Upscale",
                "Anime4K_Upscale_CNN_x2_S.glsl",
                18_638,
                "4c53ec2e287908f7ee7bcb266b0170421626d663576468b7d7dafc62962649a4",
            ),
            shaderFile(
                "Upscale",
                "Anime4K_Upscale_CNN_x2_UL.glsl",
                290_257,
                "fa7cf0ecc1cca84d8291bbff5a42b60f5816d57b4e97d42bc377235ac8db02e8",
            ),
            shaderFile(
                "Upscale",
                "Anime4K_Upscale_CNN_x2_VL.glsl",
                146_743,
                "5638fe31c37c151a3443fea3451a3ef91af073f4dbb9615f6c0d1e29db11493d",
            ),
            shaderFile(
                "Upscale+Denoise",
                "Anime4K_Upscale_Denoise_CNN_x2_L.glsl",
                73_584,
                "6cc4604c9544fd4fd9e3a75fd797511bf5fe1e626e9e1dbcee03302823a63207",
            ),
            shaderFile(
                "Upscale+Denoise",
                "Anime4K_Upscale_Denoise_CNN_x2_M.glsl",
                37_714,
                "8c72b042e2301fe66a45c3089720459148e2504cd72af16f9c0d5017ff14181e",
            ),
            shaderFile(
                "Upscale+Denoise",
                "Anime4K_Upscale_Denoise_CNN_x2_S.glsl",
                18_667,
                "1a45ad3aa20d8368399f2fd46791deed957c2fd0a4afd131cc92516827abab93",
            ),
            shaderFile(
                "Upscale+Denoise",
                "Anime4K_Upscale_Denoise_CNN_x2_UL.glsl",
                290_040,
                "38bd11e7e92ff1a615a274be912d6f2cfe67f5b43771f0383a91c6ab3d0f8cb6",
            ),
            shaderFile(
                "Upscale+Denoise",
                "Anime4K_Upscale_Denoise_CNN_x2_VL.glsl",
                146_811,
                "359c48fe5a317fbc6b706ce368401eef496e84ed98abac7a43efebca2b65d79b",
            ),
        ),
        license = ModelArtifactLicense("MIT", "$REPOSITORY/blob/$COMMIT/LICENSE"),
        hosting = ModelArtifactHosting.Upstream("$REPOSITORY/tree/$COMMIT/glsl"),
    )

    /** The most textures one pass of each file reads: its most `//!BIND` lines under one `//!DESC`. */
    val passTextures = mapOf(
        "Anime4K_AutoDownscalePre_x2.glsl" to 2,
        "Anime4K_AutoDownscalePre_x4.glsl" to 2,
        "Anime4K_Clamp_Highlights.glsl" to 2,
        "Anime4K_Restore_CNN_L.glsl" to 3,
        "Anime4K_Restore_CNN_M.glsl" to 8,
        "Anime4K_Restore_CNN_S.glsl" to 2,
        "Anime4K_Restore_CNN_Soft_L.glsl" to 3,
        "Anime4K_Restore_CNN_Soft_M.glsl" to 8,
        "Anime4K_Restore_CNN_Soft_S.glsl" to 2,
        "Anime4K_Restore_CNN_Soft_UL.glsl" to 16,
        "Anime4K_Restore_CNN_Soft_VL.glsl" to 15,
        "Anime4K_Restore_CNN_UL.glsl" to 16,
        "Anime4K_Restore_CNN_VL.glsl" to 15,
        "Anime4K_Upscale_CNN_x2_L.glsl" to 4,
        "Anime4K_Upscale_CNN_x2_M.glsl" to 7,
        "Anime4K_Upscale_CNN_x2_S.glsl" to 2,
        "Anime4K_Upscale_CNN_x2_UL.glsl" to 15,
        "Anime4K_Upscale_CNN_x2_VL.glsl" to 14,
        "Anime4K_Upscale_Denoise_CNN_x2_L.glsl" to 4,
        "Anime4K_Upscale_Denoise_CNN_x2_M.glsl" to 7,
        "Anime4K_Upscale_Denoise_CNN_x2_S.glsl" to 2,
        "Anime4K_Upscale_Denoise_CNN_x2_UL.glsl" to 15,
        "Anime4K_Upscale_Denoise_CNN_x2_VL.glsl" to 14,
    )

    private fun shaderFile(folder: String, name: String, sizeBytes: Long, sha256: String) = ModelArtifactFile(
        name = name,
        url = "https://raw.githubusercontent.com/bloc97/Anime4K/$COMMIT/glsl/$folder/$name",
        sizeBytes = sizeBytes,
        sha256 = sha256,
    )
}
