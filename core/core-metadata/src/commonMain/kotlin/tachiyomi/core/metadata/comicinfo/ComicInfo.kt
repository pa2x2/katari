package tachiyomi.core.metadata.comicinfo

import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import eu.kanade.tachiyomi.source.entry.SEntry
import kotlinx.serialization.Serializable
import nl.adaptivity.xmlutil.serialization.XmlElement
import nl.adaptivity.xmlutil.serialization.XmlSerialName
import nl.adaptivity.xmlutil.serialization.XmlValue

const val COMIC_INFO_FILE = "ComicInfo.xml"

// https://anansi-project.github.io/docs/comicinfo/schemas/v2.0
@Suppress("UNUSED")
@Serializable
@XmlSerialName("ComicInfo", "", "")
data class ComicInfo(
    val title: Title?,
    val series: Series?,
    val number: Number?,
    val volume: Volume?,
    val summary: Summary?,
    val writer: Writer?,
    val penciller: Penciller?,
    val inker: Inker?,
    val colorist: Colorist?,
    val letterer: Letterer?,
    val coverArtist: CoverArtist?,
    val translator: Translator?,
    val genre: Genre?,
    val tags: Tags?,
    val web: Web?,
    val language: LanguageIso?,
    val manga: Manga?,
    val year: Year?,
    val month: Month?,
    val day: Day?,
    val publishingStatus: PublishingStatusTachiyomi?,
    val categories: CategoriesTachiyomi?,
    val source: SourceMihon?,
) {
    @XmlElement(false)
    @XmlSerialName("xmlns:xsd", "", "")
    val xmlSchema: String = "http://www.w3.org/2001/XMLSchema"

    @XmlElement(false)
    @XmlSerialName("xmlns:xsi", "", "")
    val xmlSchemaInstance: String = "http://www.w3.org/2001/XMLSchema-instance"

    @Serializable
    @XmlSerialName("Title", "", "")
    data class Title(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Series", "", "")
    data class Series(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Number", "", "")
    data class Number(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Volume", "", "")
    data class Volume(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Summary", "", "")
    data class Summary(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Writer", "", "")
    data class Writer(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Penciller", "", "")
    data class Penciller(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Inker", "", "")
    data class Inker(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Colorist", "", "")
    data class Colorist(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Letterer", "", "")
    data class Letterer(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("CoverArtist", "", "")
    data class CoverArtist(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Translator", "", "")
    data class Translator(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Genre", "", "")
    data class Genre(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Tags", "", "")
    data class Tags(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Web", "", "")
    data class Web(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("LanguageISO", "", "")
    data class LanguageIso(@XmlValue(true) val value: String = "")

    /** Whether the book is manga; only "YesAndRightToLeft" also says how it reads. */
    @Serializable
    @XmlSerialName("Manga", "", "")
    data class Manga(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Year", "", "")
    data class Year(@XmlValue(true) val value: Int = -1)

    @Serializable
    @XmlSerialName("Month", "", "")
    data class Month(@XmlValue(true) val value: Int = -1)

    @Serializable
    @XmlSerialName("Day", "", "")
    data class Day(@XmlValue(true) val value: Int = -1)

    // The spec doesn't have a good field for this
    @Serializable
    @XmlSerialName("PublishingStatusTachiyomi", "http://www.w3.org/2001/XMLSchema", "ty")
    data class PublishingStatusTachiyomi(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("Categories", "http://www.w3.org/2001/XMLSchema", "ty")
    data class CategoriesTachiyomi(@XmlValue(true) val value: String = "")

    @Serializable
    @XmlSerialName("SourceMihon", "http://www.w3.org/2001/XMLSchema", "mh")
    data class SourceMihon(@XmlValue(true) val value: String = "")
}

/** The reading mode [ComicInfo.Manga] says: right to left for "YesAndRightToLeft"; "Yes" leaves the direction open. */
fun ComicInfo.Manga.toEntryReadingMode(): EntryReadingMode? =
    EntryReadingMode.RIGHT_TO_LEFT.takeIf { value == COMIC_INFO_MANGA_RIGHT_TO_LEFT }

/** The [ComicInfo.Manga] value for [mode]; only right to left has one. */
fun EntryReadingMode.toComicInfoManga(): ComicInfo.Manga? =
    ComicInfo.Manga(COMIC_INFO_MANGA_RIGHT_TO_LEFT).takeIf { this == EntryReadingMode.RIGHT_TO_LEFT }

private const val COMIC_INFO_MANGA_RIGHT_TO_LEFT = "YesAndRightToLeft"

enum class ComicInfoPublishingStatus(
    val comicInfoValue: String,
    val entryStatus: Int,
) {
    ONGOING("Ongoing", SEntry.ONGOING),
    COMPLETED("Completed", SEntry.COMPLETED),
    LICENSED("Licensed", SEntry.LICENSED),
    PUBLISHING_FINISHED("Publishing finished", SEntry.PUBLISHING_FINISHED),
    CANCELLED("Cancelled", SEntry.CANCELLED),
    ON_HIATUS("On hiatus", SEntry.ON_HIATUS),
    UPCOMING("Upcoming", SEntry.UPCOMING),
    DROPPED("Dropped", SEntry.DROPPED),
    UNKNOWN("Unknown", SEntry.UNKNOWN),
    ;

    companion object {
        fun toComicInfoValue(entryStatus: Int): String {
            return entries.firstOrNull { it.entryStatus == entryStatus }?.comicInfoValue
                ?: UNKNOWN.comicInfoValue
        }

        fun toEntryStatus(comicInfoValue: String?): Int {
            return entries.firstOrNull { it.comicInfoValue == comicInfoValue }?.entryStatus
                ?: UNKNOWN.entryStatus
        }
    }
}
