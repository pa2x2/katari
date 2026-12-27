package app.katari.localtitle.details

import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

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
            json.decodeFromString<LocalTitleDetails>(text)
        } catch (e: IllegalArgumentException) {
            throw UnreadableDetailsException(e)
        }
        unknownField(json.parseToJsonElement(text), LocalTitleDetails.serializer().descriptor)?.let {
            throw UnknownDetailsFieldException(it)
        }
        return details
    }

    /** The text of a file that says [details], in as few characters as it takes. */
    fun write(details: LocalTitleDetails): String = json.encodeToString(details)

    /** As [write], laid out for a person to read and change. */
    fun writeReadably(details: LocalTitleDetails): String = readableJson.encodeToString(details)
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
