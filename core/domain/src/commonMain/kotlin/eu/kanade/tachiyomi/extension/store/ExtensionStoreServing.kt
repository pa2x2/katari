package eu.kanade.tachiyomi.extension.store

import app.katari.domain.extension.model.ExtensionStore
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstalledForm

/**
 * Whether [store]'s listings are of this very extension, as opposed to another build under the same name: an apk is
 * only replaced by one signed with the same key, and a file extension is updated only from the store it came from.
 */
fun Extension.Installed.isServedBy(store: ExtensionStore): Boolean = isServedBy(store.indexUrl, store.signingKey)

/** The same for a store no longer added, known by what its listings are told by. */
fun Extension.Installed.isServedBy(storeIndexUrl: String, signingKey: String?): Boolean {
    return when (val form = form) {
        is InstalledForm.Package -> signingKey in form.signatures
        is InstalledForm.File -> storeIndexUrl == form.storeIndexUrl
    }
}
