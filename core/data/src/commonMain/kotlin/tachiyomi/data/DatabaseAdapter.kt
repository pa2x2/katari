package tachiyomi.data

import app.cash.sqldelight.ColumnAdapter
import app.cash.sqldelight.db.SqlDriver
import app.katari.core.common.extensions.JsonObjectEmpty
import eu.kanade.tachiyomi.source.entry.EntryUpdateStrategy
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.util.Date

object DateColumnAdapter : ColumnAdapter<Date, Long> {
    override fun decode(databaseValue: Long): Date = Date(databaseValue)
    override fun encode(value: Date): Long = value.time
}

object FloatColumnAdapter : ColumnAdapter<Float, Double> {
    override fun decode(databaseValue: Double): Float = databaseValue.toFloat()
    override fun encode(value: Float): Double = value.toDouble()
}

private const val LIST_OF_STRINGS_SEPARATOR = ", "
object StringListColumnAdapter : ColumnAdapter<List<String>, String> {
    override fun decode(databaseValue: String) = if (databaseValue.isEmpty()) {
        emptyList()
    } else {
        databaseValue.split(LIST_OF_STRINGS_SEPARATOR)
    }
    override fun encode(value: List<String>) = value.joinToString(
        separator = LIST_OF_STRINGS_SEPARATOR,
    )
}

/** A list kept as a JSON array, for values such as scanlators' or titles' names that may contain the separator of a joined list. */
object JsonStringListColumnAdapter : ColumnAdapter<List<String>, String> {
    private val serializer = ListSerializer(String.serializer())

    override fun decode(databaseValue: String): List<String> =
        if (databaseValue == EMPTY_JSON_ARRAY) emptyList() else Json.decodeFromString(serializer, databaseValue)

    override fun encode(value: List<String>): String = Json.encodeToString(serializer, value)
}

private const val EMPTY_JSON_ARRAY = "[]"

object UpdateStrategyColumnAdapter : ColumnAdapter<EntryUpdateStrategy, Long> {
    override fun decode(databaseValue: Long): EntryUpdateStrategy =
        EntryUpdateStrategy.entries.getOrElse(databaseValue.toInt()) { EntryUpdateStrategy.ALWAYS_UPDATE }

    override fun encode(value: EntryUpdateStrategy): Long = value.ordinal.toLong()
}

object MemoColumnAdapter : ColumnAdapter<JsonObject, ByteArray> {
    override fun decode(databaseValue: ByteArray): JsonObject {
        return decodeStoredJsonObject(databaseValue.decodeToString())
    }

    override fun encode(value: JsonObject): ByteArray {
        return value.toString().encodeToByteArray()
    }
}

/** Nearly every stored JSON object is empty, and running the parser for each of tens of thousands of rows adds up. */
internal fun decodeStoredJsonObject(text: String): JsonObject {
    return if (text == EMPTY_JSON_OBJECT) JsonObjectEmpty else Json.decodeFromString<JsonObject>(text)
}

private const val EMPTY_JSON_OBJECT = "{}"

/** The app's database, with the column adapter each of its typed columns declares. */
fun createDatabase(driver: SqlDriver): Database = Database(
    driver = driver,
    entriesAdapter = Entries.Adapter(
        genreAdapter = StringListColumnAdapter,
        update_strategyAdapter = UpdateStrategyColumnAdapter,
        memoAdapter = MemoColumnAdapter,
        alternative_titlesAdapter = JsonStringListColumnAdapter,
    ),
    chaptersAdapter = Chapters.Adapter(
        memoAdapter = MemoColumnAdapter,
        scanlatorsAdapter = JsonStringListColumnAdapter,
        preview_aspect_ratioAdapter = FloatColumnAdapter,
    ),
    chapters_renamedAdapter = Chapters_renamed.Adapter(scanlatorsAdapter = JsonStringListColumnAdapter),
    historyAdapter = History.Adapter(last_readAdapter = DateColumnAdapter),
)
