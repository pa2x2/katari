package eu.kanade.tachiyomi.source.entry

import dev.drewhamilton.poko.Poko

/**
 * Image page metadata for Entry-era manga-like media.
 *
 * @property index unique zero-based position in reading order.
 * @property url stable page or intermediate resolution URL.
 * @property imageUrl final image URL when it is already known.
 * @property musicKey key of the music playing while this page is shown, turned into a request by
 * [EntryImageSource.musicRequest] right before it plays or downloads. Pages in a row with the same key are one track; a
 * different key starts another, and `null` plays none, which stops the track playing. It must stay valid as long as
 * the host caches the page list, so not a link that expires.
 */
@Poko
class EntryImagePage(
    val index: Int,
    val url: String = "",
    val imageUrl: String? = null,
    val musicKey: String? = null,
) {
    @Deprecated("Kept for extensions built before SDK 5.2", level = DeprecationLevel.HIDDEN)
    constructor(index: Int, url: String = "", imageUrl: String? = null) : this(index, url, imageUrl, null)
}
