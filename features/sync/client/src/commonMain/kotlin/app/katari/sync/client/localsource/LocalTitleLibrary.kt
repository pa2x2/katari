package app.katari.sync.client.localsource

import tachiyomi.source.local.server.LocalTitleKey

/** The libraries on this device, for titles of the local source that join or leave them without the person doing it here. */
interface LocalTitleLibrary {
    /**
     * Puts [title] in the library of the profile [profileUuid], or of the default one where that isn't here, unless it
     * is in one of this device already. It joins in the category [categoryId], or where the profile's settings say
     * without one. Returns false where it couldn't.
     */
    suspend fun add(title: LocalTitleKey, profileUuid: String, categoryId: Long? = null): Boolean

    /**
     * Takes [title] out of the library of every profile. What was read of it stays recorded, and what is downloaded
     * stays here. Returns false where it couldn't.
     */
    suspend fun remove(title: LocalTitleKey): Boolean
}
