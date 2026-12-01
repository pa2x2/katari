package app.katari.backup.googledrive.api

import kotlinx.serialization.Serializable

/**
 * A file or folder as Drive lists it, with only the fields Katari asks for. [size] is in bytes, absent for folders;
 * [createdTime] is RFC 3339. [appProperties] are the private properties Katari set on it, which only Katari sees.
 */
@Serializable
class DriveFile(
    val id: String,
    val name: String = "",
    val size: Long? = null,
    val createdTime: String? = null,
    val trashed: Boolean = false,
    val parents: List<String> = emptyList(),
    val appProperties: Map<String, String> = emptyMap(),
)
