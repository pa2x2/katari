package eu.kanade.tachiyomi.ui.browse.extension

import app.katari.domain.extension.interactor.GetExtensionStores
import app.katari.domain.extension.model.ExtensionStore
import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.service.SourcePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

@Inject
class ExtensionStoreFilterController(
    private val preferences: SourcePreferences,
    private val getExtensionStores: GetExtensionStores,
) {
    fun changes(): Flow<ExtensionStoreFilter> {
        return combine(
            getExtensionStores.subscribe(),
            preferences.disabledExtensionStores.changes(),
            ::ExtensionStoreFilter,
        ).distinctUntilChanged()
    }

    fun showAll() {
        preferences.disabledExtensionStores.set(emptySet())
    }

    fun toggle(filter: ExtensionStoreFilter, store: ExtensionStore) {
        preferences.disabledExtensionStores.set(filter.disabledAfterToggling(store))
    }
}
