package tachiyomi.core.common.preference

/**
 * How a preference's value is held in a store of plain values by key, such as the desktop's preference file or the
 * values a sync carried, read with the semantics of Android's shared preferences: [decode] throws
 * [ClassCastException] for a stored value of another type, and an object that can't be decoded reads as the default.
 */
internal class StoredPreferenceType<T>(
    val decode: (stored: Any, default: T) -> T,
    val encode: (value: T) -> Any,
) {
    companion object {
        val string = primitive { it as String }
        val long = primitive { it as Long }
        val int = primitive { it as Int }
        val float = primitive { it as Float }
        val boolean = primitive { it as Boolean }
        val stringSet = StoredPreferenceType<Set<String>>({ stored, _ -> stored.asStringSet() }, { it.toSet() })

        fun <T> objectAsString(serializer: (T) -> String, deserializer: (String) -> T) = StoredPreferenceType(
            decode = { stored, default ->
                try {
                    deserializer(stored as String) ?: default
                } catch (_: Exception) {
                    default
                }
            },
            encode = serializer,
        )

        fun <T> objectSetAsStringSet(serializer: (T) -> String, deserializer: (String) -> T?) =
            StoredPreferenceType<Set<T>>(
                decode = { stored, default ->
                    try {
                        stored.asStringSet().mapNotNull(deserializer).toSet()
                    } catch (_: Exception) {
                        default
                    }
                },
                encode = { value -> value.map(serializer).toSet() },
            )

        private fun <T : Any> primitive(cast: (Any) -> T) = StoredPreferenceType<T>({ stored, _ ->
            cast(stored)
        }, { it })
    }
}

private fun Any.asStringSet(): Set<String> = (this as Set<*>).mapTo(LinkedHashSet()) { it as String }
