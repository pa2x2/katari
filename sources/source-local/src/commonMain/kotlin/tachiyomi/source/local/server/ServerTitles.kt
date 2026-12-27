package tachiyomi.source.local.server

import app.katari.localtitle.LocalTitleKey
import kotlinx.coroutines.flow.Flow
import okhttp3.OkHttpClient

/**
 * The person's own titles as their devices keep them on a sync server. Sync gives them; there are none while it has no
 * part in the local source.
 */
interface ServerTitles {
    /** Emits at first, and again whenever what the server has or what came here from it changed. */
    val changes: Flow<Unit>

    /** Emits each time the server was reached, so that what failed for want of it may be tried again. */
    val reached: Flow<Unit>

    /** Loads what [ServerTitleFile.address] and [ServerTitle.cover] name, which mean nothing to any other client. */
    val client: OkHttpClient

    /** The titles with their files. */
    suspend fun list(): List<ListedServerTitle>

    /** [title] as [list] gives it; null where the server has no file of it. */
    suspend fun listed(title: LocalTitleKey): ListedServerTitle?

    /** Null where the server has no file of such a title. */
    suspend fun find(title: LocalTitleKey): ServerTitle?

    /** Has the folder of [title] here compared with the server now rather than hours later, for what changed in it. */
    suspend fun lookAgain(title: LocalTitleKey)

    /**
     * Downloads [file] to its place in the title's folder here, making the folder where there is none; does nothing
     * where a file is there already. [onProgress] hears how many of its bytes have come.
     *
     * @throws ServerFileException where it can't.
     */
    suspend fun download(title: LocalTitleKey, file: ServerTitleFile, onProgress: (Long) -> Unit)

    /**
     * Deletes those of the files at [paths] in the title's folder here that were downloaded and are still as the server
     * has them. The person's own stay, and nothing changes on the server.
     */
    suspend fun deleteDownloads(title: LocalTitleKey, paths: Collection<String>)

    /** Ends [KeptBy.TITLE] for [title]; what is here stays until it is deleted. */
    suspend fun stopKeeping(title: LocalTitleKey)
}
