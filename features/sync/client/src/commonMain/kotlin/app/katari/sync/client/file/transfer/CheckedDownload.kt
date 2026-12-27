package app.katari.sync.client.file.transfer

import app.katari.sync.client.file.local.ContentDigest
import app.katari.sync.client.server.DownloadTarget
import app.katari.sync.client.server.SyncServerClient
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.records.payload.SyncedFile
import java.io.FilterOutputStream
import java.io.OutputStream

/**
 * Downloads [file] into [target], going on from what is there, and checks it against its name; [read] finds what
 * [target] holds where part of it was there before. Anything but [DownloadResult.DOWNLOADED] leaves nothing in [target]
 * that a later try would go on from.
 */
internal suspend fun SyncServerClient.downloadChecked(
    file: FileReference,
    target: DownloadTarget,
    onProgress: (Long) -> Unit = {},
    read: suspend () -> SyncedFile?,
): DownloadResult {
    var goesOn = target.length() > 0
    while (true) {
        val digested = DigestedDownload(target)
        if (!downloadFile(file, digested, onProgress)) return DownloadResult.NOT_ON_SERVER
        val content = digested.content() ?: read()
        if (content == SyncedFile(file.sha256, file.size)) return DownloadResult.DOWNLOADED
        target.open(append = false).close()
        // What was there before may have been cut off while it was written, as when the power went
        if (!goesOn) return DownloadResult.DAMAGED
        goesOn = false
    }
}

/** Names what goes into [target] on its way there, which spares reading gigabytes a second time. */
private class DigestedDownload(private val target: DownloadTarget) : DownloadTarget by target {
    private var digest: ContentDigest? = null

    override fun open(append: Boolean): OutputStream {
        val output = target.open(append)
        if (append) return output
        val content = ContentDigest().also { digest = it }
        return object : FilterOutputStream(output) {
            override fun write(byte: Int) {
                out.write(byte)
                content.write(byte)
            }

            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                out.write(bytes, offset, length)
                content.write(bytes, offset, length)
            }
        }
    }

    /** Null where it isn't the whole file that came now. */
    fun content(): SyncedFile? = digest?.content()
}

internal enum class DownloadResult {
    DOWNLOADED,
    NOT_ON_SERVER,

    /** Its bytes don't match its name. */
    DAMAGED,
}
