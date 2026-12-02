package eu.kanade.tachiyomi.ui.browse.extension

import androidx.compose.runtime.Immutable
import app.katari.domain.extension.model.ExtensionStore
import eu.kanade.tachiyomi.extension.model.Extension

@Immutable
data class ExtensionStoreFilter(
    val stores: List<ExtensionStore> = emptyList(),
    val disabledStoreUrls: Set<String> = emptySet(),
) {
    val enabledStoreCount: Int
        get() = stores.count(::isEnabled)

    val isActive: Boolean
        get() = stores.isNotEmpty() && enabledStoreCount < stores.size

    /** Whether picking stores can change the list: there is more than one, or a filter is left from when there was. */
    val isPickable: Boolean
        get() = stores.size > 1 || isActive

    /**
     * The stores left out once [store]'s chip is pressed. While every store shows, only [store] shows next; otherwise it
     * joins or leaves the stores that show, and once every store or none would show, all of them do and the filter is off.
     */
    fun disabledAfterToggling(store: ExtensionStore): Set<String> {
        val storeUrls = stores.mapTo(LinkedHashSet()) { it.indexUrl }
        val disabled = if (!isActive) {
            storeUrls - store.indexUrl
        } else if (isEnabled(store)) {
            (disabledStoreUrls intersect storeUrls) + store.indexUrl
        } else {
            (disabledStoreUrls intersect storeUrls) - store.indexUrl
        }
        return if (disabled.size == storeUrls.size) emptySet() else disabled
    }

    fun isEnabled(store: ExtensionStore): Boolean {
        return store.indexUrl !in disabledStoreUrls
    }

    fun matches(extension: Extension): Boolean {
        if (!isActive) return true

        val store = when (extension) {
            is Extension.Available -> extension.store
            // One no added store lists, such as after its store was removed, belongs to no store the filter could
            // leave out, and hiding it would hide the only place to trust or uninstall it
            is Extension.Installed -> extension.store ?: return true
        }
        return isEnabled(store)
    }
}
