package app.katari.localtitle.inside.book

import app.katari.core.archive.EpubReader
import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.inside.OpenChapter
import app.katari.localtitle.inside.epub.getTitle
import app.katari.localtitle.inside.epub.titleInside

/** An epub that is a book. */
class LocalEpub(private val epub: EpubReader) : OpenChapter, AutoCloseable by epub {
    override fun cover(): ByteArray? = epub.getCover()

    override fun titleInside() = epub.titleInside()

    override fun chapterInside(): ChapterInside? = epub.getTitle()?.let { ChapterInside(name = it) }
}
