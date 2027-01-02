package app.katari.translation.provider.server

import dev.zacsweers.metro.Inject
import tachiyomi.core.common.preference.FilePreferenceStore
import tachiyomi.core.common.preference.PreferenceFilesDirectory
import tachiyomi.core.common.preference.PreferenceStore
import java.util.concurrent.ConcurrentHashMap

/** Each connection's settings in a file of the preference folder named after it, as Android names its file. */
@Inject
class FileServerConnectionPreferenceStores(
    private val directory: PreferenceFilesDirectory,
) : ServerConnectionPreferenceStores {
    private val stores = ConcurrentHashMap<String, PreferenceStore>()

    override fun store(connection: ServerConnectionId): PreferenceStore =
        stores.getOrPut(connection.preferencesName) {
            FilePreferenceStore((directory.path / "${connection.preferencesName}.json").toNioPath())
        }
}
