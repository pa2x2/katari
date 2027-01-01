package app.katari.video.engine.mpv.proxy

import java.io.FileNotFoundException
import java.io.InputStream
import java.net.URI
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import kotlin.io.path.readText
import kotlin.io.path.toPath

/** Downloaded files that are plain paths (`file://`). */
internal class PathLocalMediaFiles : LocalMediaFiles {
    override fun name(uri: String): String = path(uri).fileName?.toString().orEmpty()

    override fun sibling(uri: String, name: String): String? = path(uri).resolveSibling(name).toUri().toString()

    override fun readText(uri: String): String = existing(uri).readText()

    override fun openFile(uri: String): OpenedLocalFile = OpenedPath(
        FileChannel.open(existing(uri), StandardOpenOption.READ),
    )

    private fun existing(uri: String): Path = path(uri).also {
        if (!Files.isRegularFile(it)) throw FileNotFoundException(uri)
    }

    private fun path(uri: String): Path {
        val parsed = URI.create(uri)
        require(parsed.scheme == "file") { "Not a file: $uri" }
        return parsed.toPath()
    }
}

private class OpenedPath(private val channel: FileChannel) : OpenedLocalFile {
    override val size: Long = channel.size()

    override fun streamFrom(offset: Long): InputStream = Channels.newInputStream(channel.position(offset))

    override fun close() = channel.close()
}
