package app.katari.sync.server.file

/** What was last worked out about files, for [size] of them; it is worked out again for those used longer ago. */
internal class RecentlyUsed<K : Any, V>(private val size: Int) {
    private val values = object : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<K, V>): Boolean = this.size > this@RecentlyUsed.size
    }

    operator fun get(key: K): V? = synchronized(values) { values[key] }

    operator fun set(key: K, value: V) = synchronized(values) { values[key] = value }
}
