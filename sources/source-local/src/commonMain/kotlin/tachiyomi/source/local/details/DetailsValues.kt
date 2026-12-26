package tachiyomi.source.local.details

import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import tachiyomi.domain.entry.model.EntryStatus

/** Reads the one of [values] that [field] names in words, such as `on hiatus`. */
internal abstract class NamedValueSerializer<T : Enum<T>>(
    private val field: String,
    private val values: List<T>,
) : KSerializer<T> {
    override val descriptor = PrimitiveSerialDescriptor("tachiyomi.source.local.details.$field", PrimitiveKind.STRING)

    protected open fun find(written: String): T? = values.find { it.words.equals(written, ignoreCase = true) }

    override fun deserialize(decoder: Decoder): T {
        val written = (decoder as JsonDecoder).decodeJsonElement()
        return (written as? JsonPrimitive)?.let { find(it.content) }
            ?: throw SerializationException("'$field' is $written, but can be ${values.joinToString { it.words }}")
    }

    override fun serialize(encoder: Encoder, value: T) = encoder.encodeString(value.words)

    private val T.words get() = name.lowercase().replace('_', ' ')
}

/** Also takes the status's number, bare or in quotes, as other apps write it. */
internal object StatusSerializer : NamedValueSerializer<EntryStatus>("status", EntryStatus.entries) {
    override fun find(written: String): EntryStatus? =
        super.find(written) ?: EntryStatus.entries.find { it.value == written.toIntOrNull() }
}

internal object ReadingModeSerializer :
    NamedValueSerializer<EntryReadingMode>("readingMode", EntryReadingMode.entries)
