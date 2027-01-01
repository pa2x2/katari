package eu.kanade.tachiyomi.source.entry.feed

/** The service no longer has the item a [EntryFeedPageRequest.anchor] names, such as one it took down. */
class EntryFeedAnchorLostException(message: String? = null) : Exception(message)
