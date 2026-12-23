package app.katari.entry.interactions.source

import tachiyomi.domain.entry.model.Entry

/** Opens the pages of the sources' sites: which sources know an address, and what it leads to. */
interface EntryDeepLinkFeature {
    /** The site [uri] is on, such as "example.com"; null when it isn't a web address. */
    fun siteOf(uri: String): String?

    /**
     * The ids of the installed sources that recognise [uri], or of those whose site it is on when none does, once the
     * sources have loaded; asks nothing of the sites.
     */
    suspend fun sourcesFor(uri: String): Set<Long>

    /**
     * Finds what [uri] opens in the source with [sourceId], one of [sourcesFor], and stores its title. A source that
     * doesn't recognise the address is searched for it, as many know their own site's addresses there.
     */
    suspend fun resolve(uri: String, sourceId: Long): EntryDeepLinkResolution
}

sealed interface EntryDeepLinkResolution {
    /** The source knows such addresses, but this one leads nowhere. */
    data object NothingFound : EntryDeepLinkResolution

    /** Searching the source for the address found more than one title. */
    data object SeveralFound : EntryDeepLinkResolution
    data class Resolved(val entry: Entry, val childId: Long? = null) : EntryDeepLinkResolution
    data class Failed(val cause: Throwable) : EntryDeepLinkResolution
}
