package app.katari.sync.server.account

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.server.file.FileTotals

/** What an account holds on the server, in the parts its [AccountSummary.storedBytes] adds up. */
data class AccountStorage(
    /** Of record payloads before compression, deletion markers included. */
    val recordBytes: Long,
    /** By category, files in their grace day included; a category it holds no file of is absent. */
    val files: Map<FileCategory, FileTotals>,
    /** The titles that the [FileCategory.LOCAL_TITLE] files make up, pictures and details among them. */
    val localTitles: Long,
    val backups: FileTotals,
)
