package app.katari.sync.client.localsource

import tachiyomi.source.local.server.LocalTitleKey

/** The libraries on this device, for titles of the local source that join one without the person adding them here. */
fun interface LocalTitleLibrary {
    /**
     * Puts [title] in the library of the profile [profileUuid], or of the default one where that is gone, unless it is
     * in one of this device already. Returns false where it couldn't.
     */
    suspend fun add(title: LocalTitleKey, profileUuid: String): Boolean
}
