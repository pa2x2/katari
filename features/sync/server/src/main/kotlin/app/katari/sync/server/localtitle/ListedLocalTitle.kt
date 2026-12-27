package app.katari.sync.server.localtitle

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.localtitle.HeldFiles
import app.katari.sync.records.localtitle.HeldTitle
import app.katari.sync.records.localtitle.LibraryRequest
import app.katari.sync.records.payload.SyncedFile
import eu.kanade.tachiyomi.source.entry.EntryType

/** What is said of a [StoredLocalTitle] beside others, without its files, of which it can have thousands. */
class ListedLocalTitle(
    val key: String,
    val type: EntryType,
    val name: String,
    val cover: SyncedFile?,
    val author: String?,
    val genre: List<String>,
    /** When the oldest of its files came, in epoch milliseconds; 0 where no device could say. */
    val addedAt: Long,
    val chapterCount: Int,
    val fileCount: Int,
    /** What of the title has reached the server. */
    val stored: HeldFiles,
    /** What each device last said it has of the title. */
    val holdings: Map<DeviceId, HeldTitle>,
    /** What the page asked devices to do with it that they haven't done yet. */
    val requests: Map<DeviceId, LibraryRequest>,
)
