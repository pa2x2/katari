package app.katari.localtitle.details

import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

/** Aniyomi's template explains its values in fields named this way. */
private const val NOTE_PREFIX = "_"

/** The file in a title's folder that says what the title is. */
object LocalTitleDetailsFile {
    const val NAME = "details.json"

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val readableJson = Json(json) { prettyPrint = true }

    /**
     * What a file holding [text] says.
     *
     * @throws UnreadableDetailsException for one that isn't JSON, or gives a field a value it can't have.
     * @throws UnknownDetailsFieldException for one with a misspelt field, which would otherwise do nothing and not say
     * so.
     */
    fun read(text: String): LocalTitleDetails {
        val details = try {
            json.decodeFromString<LocalTitleDetails>(text).withoutBlankTitle()
        } catch (e: IllegalArgumentException) {
            throw UnreadableDetailsException(e)
        }
        unknownField(json.parseToJsonElement(text), LocalTitleDetails.serializer().descriptor)?.let {
            throw UnknownDetailsFieldException(it)
        }
        return details
    }

    /**
     * What [text] says that another device or the server wrote, which may be a newer Katari: a field or a value this
     * one doesn't know is left out.
     *
     * @throws UnreadableDetailsException for one that isn't JSON, or has a list that can't be read.
     */
    fun readSent(text: String): LocalTitleDetails = try {
        val written = json.parseToJsonElement(text).jsonObject
        val known = written.filter { (name, value) -> value !is JsonPrimitive || isKnown(name, value) }
        json.decodeFromJsonElement<LocalTitleDetails>(JsonObject(known)).withoutBlankTitle()
    } catch (e: IllegalArgumentException) {
        throw UnreadableDetailsException(e)
    }

    /** A title always has a name, which its files or its folder then give. */
    private fun LocalTitleDetails.withoutBlankTitle() = if (title?.isBlank() == true) copy(title = null) else this

    private fun isKnown(name: String, value: JsonPrimitive): Boolean = try {
        val _ = json.decodeFromJsonElement<LocalTitleDetails>(JsonObject(mapOf(name to value)))
        true
    } catch (_: IllegalArgumentException) {
        false
    }

    /** The text of a file that says [details], in as few characters as it takes. */
    fun write(details: LocalTitleDetails): String = json.encodeToString(details)

    /**
     * As [write], laid out for a person to read and change, with the notes they made in the file that is replaced, which
     * held [before].
     */
    fun writeReadably(details: LocalTitleDetails, before: String?): String {
        val written = json.encodeToJsonElement(details)
        val replaced = try {
            before?.let(json::parseToJsonElement)
        } catch (_: IllegalArgumentException) {
            null
        }
        return readableJson.encodeToString(withNotes(written, replaced))
    }

    /** [written] with the notes of [before], which was at the same place in the file; a chapter and a track by its file. */
    private fun withNotes(written: JsonElement, before: JsonElement?): JsonElement = when (written) {
        is JsonObject -> {
            val replaced = (before as? JsonObject).orEmpty()
            val noted = written.mapValues { (name, value) -> withNotes(value, replaced[name]) }
            JsonObject(noted + replaced.filterKeys { it.startsWith(NOTE_PREFIX) })
        }
        is JsonArray -> {
            val replaced = (before as? JsonArray).orEmpty().filterIsInstance<JsonObject>().associateBy { it["file"] }
            JsonArray(written.map { item -> withNotes(item, (item as? JsonObject)?.let { replaced[it["file"]] }) })
        }
        is JsonPrimitive -> written
    }
}

/** The JSON can't be read; [problem] says in English what is wrong and where. */
class UnreadableDetailsException(cause: IllegalArgumentException) : Exception(cause) {
    // The first line names the place; the rest repeats the file
    val problem: String = cause.message.orEmpty().lineSequence().first()
}

/** There is no field called [field], which says where it is as well, such as `chapters[1].nmae`. */
class UnknownDetailsFieldException(val field: String) : Exception("Unknown field $field")

/** Where [written] first has a field that [expected] doesn't, null when it has none. */
private fun unknownField(written: JsonElement, expected: SerialDescriptor, place: String = ""): String? =
    when (written) {
        is JsonObject -> written.filterKeys { !it.startsWith(NOTE_PREFIX) }.firstNotNullOfOrNull { (name, value) ->
            val field = if (place.isEmpty()) name else "$place.$name"
            val index = expected.getElementIndex(name)
            if (index == CompositeDecoder.UNKNOWN_NAME) {
                field
            } else {
                unknownField(value, expected.getElementDescriptor(index), field)
            }
        }
        is JsonArray -> written.withIndex().firstNotNullOfOrNull { (index, value) ->
            unknownField(value, expected.getElementDescriptor(0), "$place[$index]")
        }
        is JsonPrimitive -> null
    }
