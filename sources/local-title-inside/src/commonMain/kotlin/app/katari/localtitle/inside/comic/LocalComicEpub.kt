package app.katari.localtitle.inside.comic

import app.katari.core.archive.EpubReader
import app.katari.localtitle.inside.epub.chapterInside
import app.katari.localtitle.inside.epub.titleInside
import eu.kanade.tachiyomi.source.entry.EntryImagePage

/** An epub whose pictures are the pages. */
class LocalComicEpub(private val epub: EpubReader) : LocalComicFile, AutoCloseable by epub {
    override fun pages(): List<EntryImagePage> =
        epub.getImagesFromPages().mapIndexed { index, image -> EntryImagePage(index, image) }

    override fun cover(): ByteArray? = epub.getCover()

    override fun titleInside() = epub.titleInside()

    override fun chapterInside() = epub.chapterInside()
}
