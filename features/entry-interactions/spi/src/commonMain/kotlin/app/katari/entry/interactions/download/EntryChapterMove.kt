package app.katari.entry.interactions.download

import tachiyomi.domain.entry.model.EntryChapter

/** A chapter whose download is stored as [former]'s and belongs to [current] now. */
data class EntryChapterMove(val former: EntryChapter, val current: EntryChapter)
