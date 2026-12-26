package tachiyomi.source.local.book

import app.katari.core.archive.EpubReader
import tachiyomi.source.local.metadata.getTitle
import tachiyomi.source.local.metadata.titleInside

internal class LocalEpub(private val epub: EpubReader) : LocalBookFile, AutoCloseable by epub {
    override val title: String? get() = epub.getTitle()

    override fun cover(): ByteArray? = epub.getCover()

    override fun titleInside() = epub.titleInside()
}
