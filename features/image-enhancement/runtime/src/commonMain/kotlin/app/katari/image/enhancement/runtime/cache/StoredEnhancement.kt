package app.katari.image.enhancement.runtime.cache

import kotlinx.serialization.Serializable

@Serializable
internal class StoredEnhancement(
    val width: Int,
    val height: Int,
    val scale: Int,
    val bands: List<StoredBand>,
)

/** Rows [top] until [top] + [height], whose PNG is [length] bytes at [offset] in the entry's pixels. */
@Serializable
internal class StoredBand(
    val top: Int,
    val height: Int,
    val offset: Long,
    val length: Long,
)
