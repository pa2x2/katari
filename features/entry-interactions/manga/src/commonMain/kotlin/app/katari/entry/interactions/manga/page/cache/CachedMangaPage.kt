package app.katari.entry.interactions.manga.page.cache

import kotlinx.serialization.Serializable

/**
 * One page of a chapter's page list as the page cache stores it. Its fields keep the names the stored lists were
 * written with, so lists cached by earlier versions still read.
 */
@Serializable
internal data class CachedMangaPage(
    val index: Int,
    val url: String = "",
    val imageUrl: String? = null,
    val musicKey: String? = null,
)
