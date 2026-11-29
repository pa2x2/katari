package eu.kanade.tachiyomi.ui.reader.setting

import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.interactions.reader.settings.ReadingMode
import kotlinx.coroutines.flow.StateFlow

internal class ReaderSettingsScreenModel(
    /** The reading mode the pages show in, with the default resolved, which picks the viewer's own settings. */
    val effectiveReadingMode: StateFlow<ReadingMode>,
    val settings: MangaReaderSettingsBindings,
    val onChangeReadingMode: (ReadingMode) -> Unit,
    val onChangeOrientation: (ReaderOrientation) -> Unit,
)
