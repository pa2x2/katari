package tachiyomi.source.local.comic

import app.katari.core.archive.EpubReader
import eu.kanade.tachiyomi.source.entry.EntryImagePage
import tachiyomi.source.local.metadata.chapterInside
import tachiyomi.source.local.metadata.titleInside

/** An epub whose pictures are the pages. */
internal class LocalComicEpub(private val epub: EpubReader) : LocalComicFile, AutoCloseable by epub {
    override fun pages(): List<EntryImagePage> =
        epub.getImagesFromPages().mapIndexed { index, image -> EntryImagePage(index, image) }

    override fun cover(): ByteArray? = epub.getCover()

    override fun titleInside() = epub.titleInside()

    override fun chapterInside() = epub.chapterInside()
}
