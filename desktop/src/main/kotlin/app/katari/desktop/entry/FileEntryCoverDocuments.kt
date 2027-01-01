package app.katari.desktop.entry

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.ui.entry.cover.EntryCoverDocuments
import okio.Source
import okio.source
import tachiyomi.domain.storage.DocumentUri
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path

/** Reads the plain file the desktop open dialog returns a `file://` URI of. */
@Inject
class FileEntryCoverDocuments : EntryCoverDocuments {
    override fun open(document: DocumentUri): Source? =
        runCatching { Files.newInputStream(Path.of(URI(document.value))).source() }.getOrNull()
}
