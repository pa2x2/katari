package eu.kanade.tachiyomi.data.library

import androidx.work.Data

internal fun LibraryUpdateInput.toWorkData(): Data = Data.Builder().putAll(encode()).build()

/**
 * The [LibraryUpdateInput] of a [LibraryUpdateJob] with input [data] and [tags], which may have been queued by an older
 * version: those kept numbers and flags as typed values, which read the same as text, marked an automatic update with a
 * tag instead, and the ones from before profiles name no profile, so they run for [activeProfileId].
 */
internal fun libraryUpdateInputOf(data: Data, tags: Set<String>, activeProfileId: Long): LibraryUpdateInput {
    val encoded = data.encoded()
    val input = LibraryUpdateInput.decode(encoded, LibraryUpdateInput.profileIdOf(encoded) ?: activeProfileId)
    return if (OLD_AUTOMATIC_TAG in tags) input.copy(automatic = true) else input
}

/** The profile the [LibraryUpdateJob] with input [data] runs for, as [libraryUpdateInputOf] reads it. */
internal fun libraryUpdateProfileIdOf(data: Data, activeProfileId: Long): Long {
    return LibraryUpdateInput.profileIdOf(data.encoded()) ?: activeProfileId
}

private fun Data.encoded(): Map<String, String> {
    return keyValueMap.entries.mapNotNull { (key, value) -> value?.let { key to it.toString() } }.toMap()
}

private const val OLD_AUTOMATIC_TAG = "LibraryUpdate-auto"
