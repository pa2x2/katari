package tachiyomi.core.common.preference

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Preferences kept in one file, as [AndroidPreferenceStore] keeps them in shared preferences: a change is visible at
 * once and written to disk in the background. Writes that are still pending when the JVM exits are written by a
 * shutdown hook, since the background writer runs on daemon threads that do not hold the exit back.
 */
class DesktopPreferenceStore(path: Path) : PreferenceStore {

    private val file = DesktopPreferenceFile(path)
    private val state = MutableStateFlow(file.read())
    private val unwritten = AtomicBoolean(false)
    private val writeRequests = Channel<Unit>(Channel.CONFLATED)
    private val writeLock = Any()
    private val writeListeners = CopyOnWriteArraySet<(String) -> Unit>()

    internal val values: StateFlow<Map<String, Any>> = state.asStateFlow()

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            writeRequests.consumeEach { flush() }
        }
        Runtime.getRuntime().addShutdownHook(Thread({ flush() }, "Preference writer"))
    }

    internal fun put(key: String, value: Any) {
        val previous = state.getAndUpdate { it + (key to value) }
        if (previous[key] != value) changed(key)
    }

    internal fun remove(key: String) {
        val previous = state.getAndUpdate { it - key }
        if (key in previous) changed(key)
    }

    /**
     * Has [listener] called with the key of every value a write changes or removes from now on, on the writing thread
     * once the new value can be read.
     */
    fun addWriteListener(listener: (String) -> Unit) {
        writeListeners += listener
    }

    fun removeWriteListener(listener: (String) -> Unit) {
        writeListeners -= listener
    }

    private fun changed(key: String) {
        requestWrite()
        writeListeners.forEach { it(key) }
    }

    /**
     * Writes the current values if a change has not reached the file yet, blocking until it has. Returns whether every
     * change is in the file.
     */
    fun flush(): Boolean {
        synchronized(writeLock) {
            if (unwritten.getAndSet(false) && !file.write(state.value)) {
                unwritten.set(true)
                return false
            }
            return true
        }
    }

    /**
     * Removes every value and the file, leaving the store as one opened on a missing file. A write that is under way
     * finishes first, so it cannot bring the file back afterwards.
     */
    fun clear() {
        val removed = synchronized(writeLock) {
            state.getAndUpdate { emptyMap() }.keys.also { unwritten.set(!file.delete()) }
        }
        removed.forEach { key -> writeListeners.forEach { it(key) } }
    }

    private fun requestWrite() {
        unwritten.set(true)
        writeRequests.trySend(Unit)
    }

    override fun getString(key: String, defaultValue: String): Preference<String> {
        return DesktopPreference(this, key, defaultValue, StoredPreferenceType.string)
    }

    override fun getLong(key: String, defaultValue: Long): Preference<Long> {
        return DesktopPreference(this, key, defaultValue, StoredPreferenceType.long)
    }

    override fun getInt(key: String, defaultValue: Int): Preference<Int> {
        return DesktopPreference(this, key, defaultValue, StoredPreferenceType.int)
    }

    override fun getFloat(key: String, defaultValue: Float): Preference<Float> {
        return DesktopPreference(this, key, defaultValue, StoredPreferenceType.float)
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Preference<Boolean> {
        return DesktopPreference(this, key, defaultValue, StoredPreferenceType.boolean)
    }

    override fun getStringSet(key: String, defaultValue: Set<String>): Preference<Set<String>> {
        return DesktopPreference(this, key, defaultValue, StoredPreferenceType.stringSet)
    }

    override fun <T> getObjectFromString(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ): Preference<T> {
        return DesktopPreference(this, key, defaultValue, StoredPreferenceType.objectAsString(serializer, deserializer))
    }

    override fun <T> getObjectSetFromStringSet(
        key: String,
        defaultValue: Set<T>,
        serializer: (T) -> String,
        deserializer: (String) -> T?,
    ): Preference<Set<T>> {
        return DesktopPreference(
            this,
            key,
            defaultValue,
            StoredPreferenceType.objectSetAsStringSet(serializer, deserializer),
        )
    }

    override fun getAll(): Map<String, *> = state.value

    /** Whether [preference] reads and writes this store. */
    fun owns(preference: Preference<*>): Boolean = preference is DesktopPreference<*> && preference.store === this
}
