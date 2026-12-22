package eu.kanade.tachiyomi.ui.reader.viewer

import eu.kanade.tachiyomi.data.database.models.decimalNumber
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import tachiyomi.domain.entry.service.calculateChapterGap

internal fun calculateChapterGap(higherReaderChapter: ReaderChapter?, lowerReaderChapter: ReaderChapter?): Int {
    val higher = higherReaderChapter?.chapter?.decimalNumber ?: return 0
    val lower = lowerReaderChapter?.chapter?.decimalNumber ?: return 0
    return calculateChapterGap(higher, lower)
}
