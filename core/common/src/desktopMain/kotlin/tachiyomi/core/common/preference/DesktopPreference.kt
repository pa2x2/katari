package tachiyomi.core.common.preference

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.util.system.logcat

/**
 * A value of a [DesktopPreferenceStore], read and written with the semantics of [AndroidPreference]: a stored value of
 * another type than the one asked for is deleted, and one an object preference cannot decode reads as the default.
 */
internal class DesktopPreference<T>(
    internal val store: DesktopPreferenceStore,
    private val key: String,
    private val defaultValue: T,
    private val type: StoredPreferenceType<T>,
) : Preference<T> {

    override fun key(): String = key

    override fun get(): T {
        val stored = store.values.value[key] ?: return defaultValue
        return try {
            type.decode(stored, defaultValue)
        } catch (_: ClassCastException) {
            logcat { "Invalid value for $key; deleting" }
            delete()
            defaultValue
        }
    }

    override fun set(value: T) {
        store.put(key, type.encode(value))
    }

    override fun isSet(): Boolean = key in store.values.value

    override fun delete() {
        store.remove(key)
    }

    override fun defaultValue(): T = defaultValue

    override fun changes(): Flow<T> {
        return store.values
            .map { it[key] }
            .distinctUntilChanged()
            .map { get() }
            .conflate()
    }

    override fun stateIn(scope: CoroutineScope): StateFlow<T> {
        return changes().stateIn(scope, SharingStarted.Eagerly, get())
    }
}
