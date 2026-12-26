package tachiyomi.source.local.details

import dev.icerock.moko.resources.StringResource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.i18n.*

internal const val DETAILS_FILE = "details.json"

internal class LocalTitleDetailsReader(
    private val json: Json,
    private val localize: (StringResource) -> String,
) {
    /**
     * The details in the title's [directory], null where it has none. A file that can't be read fails with what is
     * wrong in it rather than counting as none, which would list the chapters by the files' names instead.
     */
    fun read(directory: StorageFile): LocalTitleDetails? {
        val file = directory.findFile(DETAILS_FILE) ?: return null
        return try {
            file.openInputStream().use { json.decodeFromStream<LocalTitleDetails>(it) }
        } catch (e: IllegalArgumentException) {
            // The first line names the place; the rest repeats the file
            val problem = e.message.orEmpty().lineSequence().first()
            throw Exception(localize(MR.strings.local_details_unreadable).format(problem), e)
        }
    }
}
