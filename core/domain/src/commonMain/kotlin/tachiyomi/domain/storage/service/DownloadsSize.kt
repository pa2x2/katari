package tachiyomi.domain.storage.service

/** What the downloads folder holds, in [bytes]; while [isCounting], what has been counted of it so far. */
data class DownloadsSize(val bytes: Long, val isCounting: Boolean)
