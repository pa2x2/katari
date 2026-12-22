package app.katari.entry.interactions.source

import tachiyomi.domain.entry.model.Entry

/** Opens the pages of the sources' sites: which sources know an address, and what it leads to. */
interface EntryDeepLinkFeature {
    /** The ids of the installed sources that recognise [uri], once the sources have loaded; asks nothing of the sites. */
    suspend fun sourcesFor(uri: String): Set<Long>

    /** Finds what [uri] opens in the source with [sourceId], one of [sourcesFor], and stores its title. */
    suspend fun resolve(uri: String, sourceId: Long): EntryDeepLinkResolution
}

sealed interface EntryDeepLinkResolution {
    /** The source knows such addresses, but this one leads nowhere. */
    data object NothingFound : EntryDeepLinkResolution
    data class Resolved(val entry: Entry, val childId: Long? = null) : EntryDeepLinkResolution
    data class Failed(val cause: Throwable) : EntryDeepLinkResolution
}
