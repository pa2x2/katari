package app.katari.missingextensions.otherdevices

import app.katari.core.metro.AppCoroutineScope
import app.katari.domain.extension.interactor.GetExtensionStores
import app.katari.domain.extension.model.ExtensionStore
import app.katari.sync.client.extension.OtherDeviceExtensions
import app.katari.sync.client.kind.extension.RemovedStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.source.service.GlobalSourcePreferences
import eu.kanade.tachiyomi.extension.ExtensionManagement
import eu.kanade.tachiyomi.extension.ExtensionSystemPackages
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.store.isServedBy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.getAndSet

/**
 * The uninstalls the person chose for all their devices on another one, done here by itself where the app can. Where
 * the system asks about each uninstall, which only works while the person is there, they wait for the cards that bring
 * them up. An extension installed from a store that was removed stays while another added store serves it.
 */
@Inject
@SingleIn(AppScope::class)
class AskedUninstalls(
    otherDevices: OtherDeviceExtensions,
    getExtensionStores: GetExtensionStores,
    private val extensions: ExtensionManagement,
    private val preferences: GlobalSourcePreferences,
    @AppCoroutineScope private val scope: CoroutineScope,
    private val systemPackages: ExtensionSystemPackages? = null,
) {
    /** What is still to go here. */
    internal val pending: Flow<List<AskedUninstall>> = combine(
        otherDevices.askedRemovals(),
        combine(extensions.loaded, extensions.notLoaded) { loaded, notLoaded -> loaded + notLoaded },
        getExtensionStores.subscribe(),
        preferences.answeredExtensionRemovals.changes(),
    ) { removals, installed, stores, answered ->
        removals
            .flatMap { removal ->
                installed
                    .filter { it.pkgName in removal.pkgNames && it.wentWith(removal.store, stores) }
                    .map { AskedUninstall(it, removal.store?.name, removal.askedAt) }
            }
            .filter { it.key !in answered }
            .distinctBy { it.extension.pkgName }
    }
        .distinctUntilChanged()

    /** What waits for the person, as the system asks them about each. */
    val waiting: Flow<List<AskedUninstall>> = pending
        .map { all -> all.filter { it.asksHere() } }
        .distinctUntilChanged()

    /** Starts doing the ones the app can, for as long as it runs. */
    fun start() {
        scope.launch {
            pending.collect { all ->
                val possible = all.filterNot { it.asksHere() }
                possible.forEach { extensions.uninstall(it.extension) }
                if (possible.isNotEmpty()) answer(possible)
            }
        }
    }

    fun uninstall(asked: List<AskedUninstall>) {
        asked.forEach { extensions.uninstall(it.extension) }
    }

    /** [asked] stay here, and aren't offered as another device's uninstalls either. */
    fun keep(asked: List<AskedUninstall>) {
        preferences.declinedOtherDeviceUninstalls.getAndSet { names -> names + asked.map { it.extension.pkgName } }
        answer(asked)
    }

    /** Whether this came from the removed [store] and no store of [added] serves it; always without a store. */
    private fun Extension.Installed.wentWith(store: RemovedStore?, added: List<ExtensionStore>): Boolean =
        store == null || (isServedBy(store.indexUrl, store.signingKey) && added.none(::isServedBy))

    private fun AskedUninstall.asksHere() = systemPackages?.asksBeforeUninstall(extension) == true

    private fun answer(asked: List<AskedUninstall>) {
        preferences.answeredExtensionRemovals.getAndSet { answered -> answered + asked.map { it.key } }
    }
}

/** An extension to uninstall here as the person chose for all their devices. */
data class AskedUninstall(
    val extension: Extension.Installed,
    /** The removed store it went with; null when it was uninstalled by itself. */
    val storeName: String?,
    /** Epoch milliseconds. */
    val askedAt: Long,
) {
    internal val key: String get() = "${extension.pkgName}:$askedAt"
}
