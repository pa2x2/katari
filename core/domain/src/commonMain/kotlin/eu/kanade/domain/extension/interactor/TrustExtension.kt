package eu.kanade.domain.extension.interactor

import app.katari.domain.extension.model.ExtensionStore
import app.katari.domain.extension.repository.ExtensionStoreRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.source.service.GlobalSourcePreferences
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstalledForm
import eu.kanade.tachiyomi.extension.store.isServedBy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import tachiyomi.core.common.preference.getAndSet

/**
 * What the app may run: extensions an added store vouches for, the exact versions of those whose store was deleted
 * since, and the exact versions the user trusted by hand.
 */
@Inject
@SingleIn(AppScope::class)
class TrustExtension(
    private val preferences: GlobalSourcePreferences,
    private val repository: ExtensionStoreRepository,
) {
    // Remembering reads and writes the set, so a revocation in between would be undone
    private val storeTrustLock = Any()

    fun isTrusted(
        pkgName: String,
        versionCode: Long,
        fingerprints: List<String>,
        stores: List<ExtensionStore>,
    ): Boolean {
        val trustedFingerprints = stores.mapNotNullTo(HashSet()) { it.signingKey }
        return trustedFingerprints.any { fingerprints.contains(it) } ||
            isTrusted(trustKey(pkgName, versionCode, fingerprints.last()))
    }

    /**
     * A file extension is trusted while the store it was installed from is added, since adding a store that doesn't
     * sign its extensions is what trusts them, or when this very file is trusted.
     */
    fun isTrusted(pkgName: String, sha256: String, storeIndexUrl: String, stores: List<ExtensionStore>): Boolean {
        return stores.any { it.indexUrl == storeIndexUrl } ||
            isTrusted(trustKey(pkgName, versionCode = 0, sha256))
    }

    private fun isTrusted(key: String): Boolean =
        key in preferences.trustedExtensions.get() || key in preferences.storeTrustedExtensions.get()

    fun trust(pkgName: String, versionCode: Long, signatureHash: String) {
        preferences.trustedExtensions.getAndSet { exts ->
            // Remove previously trusted versions
            val removed = exts.filterNot { it.startsWith("$pkgName:") }.toMutableSet()

            removed.also { it += trustKey(pkgName, versionCode, signatureHash) }
        }
    }

    /**
     * Keeps trusting what an added store vouches for among the [installed] extensions, all there are, once that store
     * is deleted. Only these versions and files: another one, or one installed again later, has to be trusted anew.
     */
    suspend fun rememberStoreTrust(installed: Collection<Extension.Installed>) {
        val stores = repository.getAll()
        synchronized(storeTrustLock) {
            val remembered = preferences.storeTrustedExtensions.get()
            val current = installed.mapNotNullTo(HashSet()) { extension ->
                extension.trustKey()?.takeIf { it in remembered || stores.any(extension::isServedBy) }
            }
            if (current != remembered) preferences.storeTrustedExtensions.set(current)
        }
    }

    fun revokeAll() {
        synchronized(storeTrustLock) { preferences.storeTrustedExtensions.delete() }
        preferences.trustedExtensions.delete()
    }

    /**
     * Emits whenever what counts as trusted changes, either because a store was added or removed or
     * because an extension was trusted or had its trust revoked. Every source replays its current
     * value, which is dropped.
     */
    fun changes(): Flow<Unit> {
        return merge(
            // Stores are rewritten whenever their index is refreshed, so only what vouches for extensions matters here:
            // a signing store's key, or an unsigned store itself
            repository.getAllAsFlow()
                .map { stores -> stores.mapTo(HashSet()) { it.signingKey ?: it.indexUrl } }
                .distinctUntilChanged()
                .drop(1),
            preferences.trustedExtensions.changes()
                .distinctUntilChanged()
                .drop(1),
            // Filled as extensions load, which trusts nothing new, so only a revocation counts
            preferences.storeTrustedExtensions.changes()
                .drop(1)
                .filter { it.isEmpty() },
        )
            .map {}
    }

    private fun Extension.Installed.trustKey(): String? = when (val form = form) {
        is InstalledForm.Package -> form.signatures.lastOrNull()?.let { trustKey(pkgName, versionCode, it) }
        is InstalledForm.File -> trustKey(pkgName, versionCode, form.sha256)
    }

    private fun trustKey(pkgName: String, versionCode: Long, hash: String) = "$pkgName:$versionCode:$hash"
}
