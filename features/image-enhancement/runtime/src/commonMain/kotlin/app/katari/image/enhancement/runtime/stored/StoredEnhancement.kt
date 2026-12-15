package app.katari.image.enhancement.runtime.stored

import kotlinx.serialization.Serializable

@Serializable
internal class StoredEnhancement(
    val width: Int,
    val height: Int,
    val scale: Int,
    val bands: List<StoredBand>,
)

/** Rows [top] until [top] + [height], whose encoded image is [length] bytes at [offset] after the manifest. */
@Serializable
internal class StoredBand(
    val top: Int,
    val height: Int,
    val offset: Long,
    val length: Long,
)
