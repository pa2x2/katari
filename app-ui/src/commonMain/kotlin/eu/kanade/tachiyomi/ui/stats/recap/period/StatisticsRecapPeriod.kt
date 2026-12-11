package eu.kanade.tachiyomi.ui.stats.recap.period

import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * The days a recap covers, both ends included. Java-serializable so screens holding one survive process death, and
 * serializable as data so a notification that opens one is still answered by a later run of the app.
 */
@Serializable
sealed interface StatisticsRecapPeriod : java.io.Serializable {
    val start: LocalDate
    val end: LocalDate

    /** A calendar year; [end] is before Dec 31 while the year is still going. */
    @Serializable
    data class Year(
        val year: Int,
        @Serializable(with = IsoDateSerializer::class)
        override val end: LocalDate = LocalDate.of(year, 12, 31),
    ) : StatisticsRecapPeriod {
        override val start: LocalDate get() = LocalDate.of(year, 1, 1)
        val isSoFar: Boolean get() = end.isBefore(LocalDate.of(year, 12, 31))
    }

    @Serializable
    data class Month(@Serializable(with = IsoMonthSerializer::class) val month: YearMonth) : StatisticsRecapPeriod {
        override val start: LocalDate get() = month.atDay(1)
        override val end: LocalDate get() = month.atEndOfMonth()
    }

    /**
     * Any window shown on the Statistics dashboard, shared as a summary card only.
     *
     * @param startDate null to start at the first recorded activity.
     * @param label how the window reads on the card, such as "Last 30 days".
     */
    @Serializable
    data class Window(
        @Serializable(with = IsoDateSerializer::class)
        val startDate: LocalDate?,
        @Serializable(with = IsoDateSerializer::class)
        override val end: LocalDate,
        val type: EntryType?,
        val label: String,
    ) : StatisticsRecapPeriod {
        // Activity is recorded with epoch timestamps, so nothing predates 1970.
        override val start: LocalDate get() = startDate ?: LocalDate.of(1970, 1, 1)
    }
}

val StatisticsRecapPeriod.lengthInDays: Long get() = ChronoUnit.DAYS.between(start, end) + 1L

/**
 * The same span one year or month earlier, so a year still going is compared with the same days of the year before.
 * Null for windows, which have no natural predecessor.
 */
fun StatisticsRecapPeriod.previous(): StatisticsRecapPeriod? = when (this) {
    is StatisticsRecapPeriod.Year -> StatisticsRecapPeriod.Year(year - 1, end.minusYears(1L))
    is StatisticsRecapPeriod.Month -> StatisticsRecapPeriod.Month(month.minusMonths(1L))
    is StatisticsRecapPeriod.Window -> null
}

private object IsoDateSerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("eu.kanade.tachiyomi.ui.stats.recap.period.IsoDate", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}

private object IsoMonthSerializer : KSerializer<YearMonth> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("eu.kanade.tachiyomi.ui.stats.recap.period.IsoMonth", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: YearMonth) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): YearMonth = YearMonth.parse(decoder.decodeString())
}
