package app.katari.sync.server.file

import app.katari.sync.protocol.file.FileCategory

/** Which files each account has in the data directory, and when each was last uploaded or claimed. */
interface StoredFileIndex {
    /** Adds the file, or moves its claim forward if it is already there. */
    fun record(file: StoredFile, size: Long, claimedAtMillis: Long)

    /** Moves the file's claim forward and returns whether the index has it. */
    fun claim(file: StoredFile, claimedAtMillis: Long): Boolean

    fun contains(file: StoredFile): Boolean

    /** Notes [atMillis] for each file no live record lists any more, and forgets it for each one a record lists again. */
    fun noteUnlisted(atMillis: Long)

    /** Files no live record lists, last claimed and [noteUnlisted] before [beforeMillis]. */
    fun unlistedBefore(beforeMillis: Long): List<StoredFile>

    /** Removes the file if it is still one of [unlistedBefore], and returns whether it did. */
    fun removeIfUnlistedBefore(file: StoredFile, beforeMillis: Long): Boolean

    /** The account's files no live record lists, last claimed before [claimedBeforeMillis], those unlisted longest first. */
    fun unlisted(accountId: Long, claimedBeforeMillis: Long): List<UnlistedFile>

    fun remove(file: StoredFile)

    /** The files the account's live records list that the index has. */
    fun referencedTotals(accountId: Long): FileTotals

    fun removeAccount(accountId: Long)
}

data class StoredFile(
    val accountId: Long,
    val category: FileCategory,
    val sha256: String,
)

data class UnlistedFile(
    val file: StoredFile,
    val size: Long,
)

data class FileTotals(
    val files: Long,
    val bytes: Long,
)
