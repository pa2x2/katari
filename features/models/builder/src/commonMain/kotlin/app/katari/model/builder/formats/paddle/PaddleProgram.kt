package app.katari.model.builder.formats.paddle

import app.katari.model.builder.UnsupportedModelException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.io.File

internal sealed interface PaddleAttribute {
    data class IntValue(val value: Long) : PaddleAttribute

    data class FloatValue(val value: Double) : PaddleAttribute

    data class BoolValue(val value: Boolean) : PaddleAttribute

    data class Text(val value: String) : PaddleAttribute

    data class Values(val items: List<PaddleAttribute>) : PaddleAttribute
}

/**
 * One operation of a PIR program. Values are numbered program-wide; an absent optional input is value 0.
 * [outputShapes] hold -1 for a dimension known only at run time, and null for an output that isn't a tensor.
 */
internal class PaddleOp(
    val kind: String,
    val attributes: Map<String, PaddleAttribute>,
    val inputs: List<Int>,
    val outputs: List<Int>,
    val outputShapes: List<List<Int>?>,
    val parameterName: String?,
) {
    fun long(name: String): Long? = (attributes[name] as? PaddleAttribute.IntValue)?.value

    fun int(name: String): Int? = long(name)?.toInt()

    fun double(name: String): Double? = when (val value = attributes[name]) {
        is PaddleAttribute.FloatValue -> value.value
        is PaddleAttribute.IntValue -> value.value.toDouble()
        else -> null
    }

    fun bool(name: String): Boolean? = (attributes[name] as? PaddleAttribute.BoolValue)?.value

    fun text(name: String): String? = (attributes[name] as? PaddleAttribute.Text)?.value

    fun longs(name: String): List<Long>? = (attributes[name] as? PaddleAttribute.Values)?.items?.map {
        (it as? PaddleAttribute.IntValue)?.value
            ?: throw UnsupportedModelException("attribute $name of $kind holds ${it::class.simpleName}")
    }

    fun ints(name: String): List<Int>? = longs(name)?.map(Long::toInt)

    fun doubles(name: String): List<Double>? = (attributes[name] as? PaddleAttribute.Values)?.items?.map {
        (it as? PaddleAttribute.FloatValue)?.value
            ?: throw UnsupportedModelException("attribute $name of $kind holds ${it::class.simpleName}")
    }

    fun missing(name: String): Nothing = throw UnsupportedModelException("$kind without attribute $name")
}

/** The operations of an `inference.json`, a PIR program in Paddle's JSON serialization, in program order. */
internal fun readPaddleProgram(file: File): List<PaddleOp> {
    val root = Json.parseToJsonElement(file.readText()).jsonObject
    val block = root.getValue("program").jsonObject.getValue("regions").jsonArray.single().jsonObject
        .getValue("blocks").jsonArray.single().jsonObject
    return block.getValue("ops").jsonArray.map { readOp(it.jsonObject) }
}

private fun readOp(raw: JsonObject): PaddleOp {
    val name = raw.getValue("#").jsonPrimitive.content
    val isParameter = name == PARAMETER
    val rawAttributes = raw["A"]?.jsonArray.orEmpty()
    val outputs = when (val element = raw["O"]) {
        null -> emptyList()
        is JsonArray -> element.map { it.jsonObject }
        else -> listOf(element.jsonObject)
    }
    return PaddleOp(
        kind = if (isParameter) PARAMETER else name.substringAfter('.'),
        attributes = if (isParameter) {
            emptyMap()
        } else {
            rawAttributes.mapNotNull { attribute ->
                val entry = attribute.jsonObject
                attributeValue(entry.getValue("AT").jsonObject)?.let { entry.getValue("N").jsonPrimitive.content to it }
            }.toMap()
        },
        inputs = raw["I"]?.jsonArray.orEmpty().map { it.jsonObject["%"]?.jsonPrimitive?.int ?: 0 },
        outputs = outputs.map { it["%"]?.jsonPrimitive?.int ?: 0 },
        outputShapes = outputs.map(::tensorShape),
        parameterName = if (isParameter) rawAttributes[PARAMETER_NAME_INDEX].jsonPrimitive.content else null,
    )
}

/** A parameter op names the `.pdiparams` tensor it loads at this index of its attribute list. */
private const val PARAMETER_NAME_INDEX = 3
private const val PARAMETER = "p"

private fun tensorShape(output: JsonObject): List<Int>? {
    val type = output["TT"]?.jsonObject ?: return null
    if (type["#"]?.jsonPrimitive?.content != DENSE_TENSOR) return null
    return type.getValue("D").jsonArray[1].jsonArray.map { it.jsonPrimitive.int }
}

private const val DENSE_TENSOR = "0.t_dtensor"

/** Attribute types the converter reads; places and other runtime hints are dropped. */
private fun attributeValue(typed: JsonObject): PaddleAttribute? {
    val data: JsonElement = typed["D"] ?: return null
    return when (typed.getValue("#").jsonPrimitive.content) {
        "0.a_i32", "0.a_i64" -> PaddleAttribute.IntValue(data.jsonPrimitive.long)
        "0.a_f32", "0.a_f64" -> PaddleAttribute.FloatValue(data.jsonPrimitive.double)
        "0.a_bool" -> PaddleAttribute.BoolValue(data.jsonPrimitive.boolean)
        "0.a_str", "1.a_dtype" -> PaddleAttribute.Text(data.jsonPrimitive.content)
        "0.a_array" -> PaddleAttribute.Values(data.jsonArray.mapNotNull { attributeValue(it.jsonObject) })
        "1.a_intarray" -> PaddleAttribute.Values(
            data.jsonArray.map { PaddleAttribute.IntValue((it as JsonPrimitive).long) },
        )
        else -> null
    }
}
