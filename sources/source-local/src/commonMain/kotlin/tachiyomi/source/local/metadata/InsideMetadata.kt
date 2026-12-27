package tachiyomi.source.local.metadata

import app.katari.localtitle.chapter.ChapterInside
import tachiyomi.source.local.LocalEntryChapterMetadata

/** Takes what the chapter's file says [inside], and leaves what it leaves out as it was found. */
internal fun LocalEntryChapterMetadata.copyFromInside(inside: ChapterInside) {
    inside.name?.let { name = it }
    inside.number?.let { number = it }
    inside.group?.let { group = it }
    inside.scanlators?.let { scanlators = it }
    inside.language?.let { language = it }
    inside.date?.let { dateUpload = it }
}
