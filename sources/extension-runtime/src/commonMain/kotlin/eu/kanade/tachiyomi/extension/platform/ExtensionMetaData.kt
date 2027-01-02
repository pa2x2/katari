package eu.kanade.tachiyomi.extension.platform

/**
 * A package's application meta-data, read as Android's `Bundle` reads it: a typed read of a key missing or of another
 * type gives `null`, 0 or `false`, and [get] gives the value as the build wrote it, whatever its type.
 */
class ExtensionMetaData(private val values: Map<String, Any?>) {
    fun getString(key: String): String? = values[key] as? String

    fun getInt(key: String): Int = values[key] as? Int ?: 0

    fun getBoolean(key: String): Boolean = values[key] as? Boolean ?: false

    fun get(key: String): Any? = values[key]

    fun containsKey(key: String): Boolean = key in values
}
