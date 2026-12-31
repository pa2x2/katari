package app.katari.sync.server.localtitle.download

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.records.localtitle.LocalFilePayload
import app.katari.sync.server.file.FileTransfers
import app.katari.sync.server.file.RecentlyUsed
import app.katari.sync.server.localtitle.LocalTitles
import app.katari.sync.server.token.BearerTokens
import java.nio.file.Path
import java.security.SecureRandom

/**
 * The files of an account's titles as the person saves them from the web page: one as it is, or several in a
 * [TitleZip].
 *
 * A browser saves a large download as it comes only from an address, which can't hold the paths of hundreds of files.
 * So the page has a zip prepared first, and gets a short id for it.
 */
class TitleDownloads(
    private val titles: LocalTitles,
    private val files: FileTransfers,
    private val random: SecureRandom,
) {
    private val zips = RecentlyUsed<Pair<Long, String>, TitleZip>(REMEMBERED_ZIPS)

    /** The file at [path] of the title [key] names; null when the server doesn't have it. */
    internal fun file(accountId: Long, key: String, path: String): StoredTitleFile? =
        titles.find(accountId, key)?.files?.find { it.path == path }?.let { stored(accountId, it) }

    /**
     * Prepares a zip of the files at [paths] of the title [key] names, or of all it has, but for those [without]; null
     * without that title.
     */
    internal fun prepareZip(
        accountId: Long,
        key: String,
        paths: Set<String>? = null,
        without: Set<String> = emptySet(),
    ): PreparedZip? {
        val title = titles.find(accountId, key) ?: return null
        val wanted = (paths ?: title.files.mapTo(HashSet()) { it.path }) - without
        val stored = title.files.filter { it.path in wanted }.mapNotNull { stored(accountId, it) }.sortedBy { it.path }
        val leftOut = wanted.size - stored.size
        if (stored.isEmpty()) return PreparedZip(id = null, leftOut)
        val id = BearerTokens.generate(random)
        zips[accountId to id] = TitleZip(title.id.folder, stored)
        return PreparedZip(id, leftOut)
    }

    /** Null for a zip that others were prepared after for too long, or that isn't this account's. */
    internal fun zip(accountId: Long, id: String): TitleZip? = zips[accountId to id]

    private fun stored(accountId: Long, file: LocalFilePayload): StoredTitleFile? {
        val content = file.content.value
        if (content.sender != null) return null
        return files.download(accountId, FileCategory.LOCAL_TITLE, content.file.sha256)
            ?.let { StoredTitleFile(file.path, content.isPictureFolder, content.modifiedAt, it) }
    }

    private companion object {
        const val REMEMBERED_ZIPS = 200
    }
}

internal class PreparedZip(
    /** Null when the server has none of the files. */
    val id: String?,
    /** How many of the files the server doesn't have. */
    val leftOut: Int,
)

/** A file of a title that the server has all of. */
internal class StoredTitleFile(
    /** Where it lies in the title's folder, with `/` between folders. */
    val path: String,
    val isPictureFolder: Boolean,
    /** Epoch milliseconds. */
    val modifiedAt: Long,
    /** Of a folder of pictures, the pack of it ([app.katari.localtitle.chapter.PictureFolder]). */
    val content: Path,
) {
    /** What it is saved as by itself. The pack of a folder of pictures is what comic readers know as a CBZ. */
    val downloadName: String get() = path.substringAfterLast('/') + if (isPictureFolder) ".cbz" else ""
}
