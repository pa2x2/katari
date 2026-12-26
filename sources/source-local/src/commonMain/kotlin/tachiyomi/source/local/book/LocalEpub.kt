package tachiyomi.source.local.book

import app.katari.core.archive.EpubReader
import tachiyomi.source.local.LocalEntryMetadata
import tachiyomi.source.local.metadata.fillBookMetadata
import tachiyomi.source.local.metadata.getTitle

internal class LocalEpub(private val epub: EpubReader) : LocalBookFile, AutoCloseable by epub {
    override val title: String? get() = epub.getTitle()

    override fun cover(): ByteArray? = epub.getCover()

    override fun fillMetadata(entry: LocalEntryMetadata) = epub.fillBookMetadata(entry)
}
