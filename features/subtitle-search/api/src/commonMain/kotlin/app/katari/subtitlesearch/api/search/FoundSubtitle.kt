package app.katari.subtitlesearch.api.search

import app.katari.language.api.tag.LanguageTag
import app.katari.subtitlesearch.api.service.SubtitleServiceId

/**
 * A subtitle a service found.
 *
 * @property fileId the service's own id for downloading it.
 * @property release the name of the release it was made for, such as "[SubsPlease] Sousou no Frieren - 20 (1080p)".
 * @property hearingImpaired it describes sounds as well as speech.
 * @property trusted its uploader is one the service trusts.
 * @property foreignPartsOnly it translates only what is spoken in other languages than the main one.
 */
data class FoundSubtitle(
    val service: SubtitleServiceId,
    val fileId: String,
    val release: String,
    val language: LanguageTag,
    val downloads: Int,
    val hearingImpaired: Boolean,
    val aiTranslated: Boolean,
    val machineTranslated: Boolean,
    val trusted: Boolean,
    val foreignPartsOnly: Boolean,
)
