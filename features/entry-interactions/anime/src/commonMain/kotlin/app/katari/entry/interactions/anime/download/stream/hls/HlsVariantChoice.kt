package app.katari.entry.interactions.anime.download.stream.hls

import app.katari.entry.interactions.anime.stream.rankByHeight
import tachiyomi.domain.entry.model.PreferredHeight

/** The variant an HLS download keeps and the renditions it plays with. */
internal class HlsVariantChoice(val variant: HlsVariant, val renditions: List<HlsRendition>)

/**
 * What an HLS download keeps of [master], by the rule a DASH download follows: the variant [preferredHeight] picks
 * among those whose codecs [isDecodable] accepts (all of them when it accepts none), the highest bandwidth of a
 * height first, or the lowest when the setting saves data; then the audio, subtitle and closed-caption renditions of
 * that variant's groups.
 */
internal fun chooseHlsVariant(
    master: HlsMasterPlaylist,
    preferredHeight: PreferredHeight,
    isDecodable: (codecs: String?) -> Boolean,
): HlsVariantChoice {
    val candidates = master.playableVariants(isDecodable)
    val byBandwidth = if (preferredHeight == PreferredHeight.Lowest) {
        candidates.sortedBy(HlsVariant::bandwidth)
    } else {
        candidates.sortedByDescending(HlsVariant::bandwidth)
    }
    val variant = rankByHeight(byBandwidth, preferredHeight, HlsVariant::height).firstOrNull() ?: byBandwidth.first()
    val renditions = master.renditions.filter { rendition ->
        rendition.groupId != null && when (rendition.type) {
            "AUDIO" -> rendition.groupId == variant.audioGroup
            "SUBTITLES" -> rendition.groupId == variant.subtitlesGroup
            "CLOSED-CAPTIONS" -> rendition.groupId == variant.closedCaptionsGroup
            else -> false
        }
    }
    return HlsVariantChoice(variant, renditions)
}

/** The variants whose codecs [isDecodable] accepts, or all of them when it accepts none. */
internal fun HlsMasterPlaylist.playableVariants(isDecodable: (codecs: String?) -> Boolean): List<HlsVariant> {
    if (variants.isEmpty()) throw UnsupportedOperationException("Master playlist without variants")
    return variants.filter { isDecodable(it.codecs) }.ifEmpty { variants }
}
