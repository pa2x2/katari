package app.katari.entry.interactions.manga.media.immersive

import app.katari.entry.viewer.settings.ViewerSettingBinding
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

internal data class MangaImmersiveMedia(
    val readerChapter: ReaderChapter,
    val initialPageIndex: Int,
    val entry: Entry,
    val child: EntryChapter,
    val keepScreenOn: ViewerSettingBinding<Boolean>,
) {
    val pages: List<ReaderPage>
        get() = readerChapter.pages.orEmpty()
}
