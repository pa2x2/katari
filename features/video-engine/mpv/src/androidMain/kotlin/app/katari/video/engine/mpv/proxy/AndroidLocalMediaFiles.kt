package app.katari.video.engine.mpv.proxy

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.net.Uri
import app.katari.video.engine.spi.loading.siblingDocumentUri
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.InputStream

/** Downloaded files on Android: documents of the storage tree (`content://`) and plain paths (`file://`). */
internal class AndroidLocalMediaFiles(context: Context) : LocalMediaFiles {
    private val paths = PathLocalMediaFiles()
    private val documents = DocumentLocalMediaFiles(context)

    private fun filesOf(uri: String): LocalMediaFiles = if (Uri.parse(uri).scheme == "file") paths else documents

    override fun name(uri: String): String = filesOf(uri).name(uri)

    override fun sibling(uri: String, name: String): String? = filesOf(uri).sibling(uri, name)

    override fun readText(uri: String): String = filesOf(uri).readText(uri)

    override fun openFile(uri: String): OpenedLocalFile = filesOf(uri).openFile(uri)
}

private class DocumentLocalMediaFiles(private val context: Context) : LocalMediaFiles {
    override fun name(uri: String): String = Uri.parse(uri).lastPathSegment.orEmpty().substringAfterLast('/')

    override fun sibling(uri: String, name: String): String? = siblingDocumentUri(Uri.parse(uri), name)?.toString()

    override fun readText(uri: String): String =
        context.contentResolver.openInputStream(Uri.parse(uri))?.use { it.bufferedReader().readText() }
            ?: throw FileNotFoundException(uri)

    override fun openFile(uri: String): OpenedLocalFile {
        val descriptor = context.contentResolver.openAssetFileDescriptor(Uri.parse(uri), "r")
            ?: throw FileNotFoundException(uri)
        return OpenedDocument(descriptor)
    }
}

private class OpenedDocument(private val descriptor: AssetFileDescriptor) : OpenedLocalFile {
    override val size: Long = descriptor.length.takeIf { it != AssetFileDescriptor.UNKNOWN_LENGTH }
        ?: descriptor.parcelFileDescriptor.statSize

    override fun streamFrom(offset: Long): InputStream = FileInputStream(descriptor.fileDescriptor).apply {
        channel.position(descriptor.startOffset + offset)
    }

    override fun close() = descriptor.close()
}
