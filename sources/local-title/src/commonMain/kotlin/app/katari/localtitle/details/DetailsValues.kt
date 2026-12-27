package app.katari.localtitle.details

import app.katari.core.common.entry.EntryStatus
import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive

/** As `details.json` writes it. */
val EntryStatus.inDetails: String get() = words

/** As `details.json` writes it. */
val EntryReadingMode.inDetails: String get() = words

private val Enum<*>.words get() = name.lowercase().replace('_', ' ')

/** Reads the one of [values] that [field] names in words, such as `on hiatus`. */
internal abstract class NamedValueSerializer<T : Enum<T>>(
    private val field: String,
    private val values: List<T>,
) : KSerializer<T> {
    override val descriptor = PrimitiveSerialDescriptor("app.katari.localtitle.details.$field", PrimitiveKind.STRING)

    protected open fun find(written: String): T? = values.find { it.words.equals(written, ignoreCase = true) }

    override fun deserialize(decoder: Decoder): T {
        val written = (decoder as JsonDecoder).decodeJsonElement()
        return (written as? JsonPrimitive)?.let { find(it.content) }
            ?: throw SerializationException("'$field' is $written, but can be ${values.joinToString { it.words }}")
    }

    override fun serialize(encoder: Encoder, value: T) = encoder.encodeString(value.words)
}

/** Also takes the status's number, bare or in quotes, as other apps write it. */
internal object StatusSerializer : NamedValueSerializer<EntryStatus>("status", EntryStatus.entries) {
    override fun find(written: String): EntryStatus? =
        super.find(written) ?: EntryStatus.entries.find { it.value == written.toIntOrNull() }
}

internal object ReadingModeSerializer :
    NamedValueSerializer<EntryReadingMode>("readingMode", EntryReadingMode.entries)
