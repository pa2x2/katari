package app.katari.sync.server.localtitle

import app.katari.sync.records.library.LibraryRecords
import app.katari.sync.server.record.payloads
import app.katari.sync.server.storage.ServerStorage
import kotlinx.serialization.Serializable

/** A profile whose library a title can join on a device. */
@Serializable
internal class LibraryProfile(val uuid: String, val name: String, val categories: List<LibraryCategory>)

/** A category a person made, by the key of its record. */
@Serializable
internal class LibraryCategory(val key: String, val name: String)

/** The profiles of the account and their categories, each as the apps order them. */
internal fun ServerStorage.libraryPlaces(accountId: Long): List<LibraryProfile> = read {
    val categories = payloads(accountId, LibraryRecords.CATEGORY).entries
        .sortedBy { it.value.order.value }
        .groupBy({ it.value.profileUuid }) { LibraryCategory(it.key, it.value.name.value) }
    payloads(accountId, LibraryRecords.PROFILE).values
        .filterNot { it.archived.value }
        .sortedBy { it.position.value }
        .map { LibraryProfile(it.uuid, it.name.value, categories[it.uuid].orEmpty()) }
}
