package app.katari.sync.client.localsource

import tachiyomi.source.local.server.LocalTitleKey

/** The libraries on this device, for titles of the local source that join or leave them without the person doing it here. */
interface LocalTitleLibrary {
    /**
     * Puts [title] in the library of the profile [profileUuid], or of the default one where that is gone, unless it is
     * in one of this device already. Returns false where it couldn't.
     */
    suspend fun add(title: LocalTitleKey, profileUuid: String): Boolean

    /** Takes [title], which is gone, out of the library of every profile. What was read of it stays recorded. */
    suspend fun remove(title: LocalTitleKey)
}
