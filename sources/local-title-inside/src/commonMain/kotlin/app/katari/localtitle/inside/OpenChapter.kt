package app.katari.localtitle.inside

import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.details.LocalTitleDetails

/** An open file that is a chapter of a title, read for what it says about itself. */
interface OpenChapter : AutoCloseable {
    /** The picture to show the title with. */
    fun cover(): ByteArray?

    /** What the file says about the title it is from. */
    fun titleInside(): LocalTitleDetails?

    fun chapterInside(): ChapterInside?
}
