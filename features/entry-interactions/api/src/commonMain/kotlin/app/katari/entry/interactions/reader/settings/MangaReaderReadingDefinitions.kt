package app.katari.entry.interactions.reader.settings

import app.katari.entry.viewer.settings.ViewerSettingDefinition

/**
 * Reading mode, chapter flow, and library-facing reading settings owned by the manga reader surface.
 */
class MangaReaderReadingDefinitions(
    val readingMode: ViewerSettingDefinition<Int>,
    val orientation: ViewerSettingDefinition<Int>,
    val chapterTransition: ViewerSettingDefinition<ChapterTransitionMode>,
    val prepareNextChapter: ViewerSettingDefinition<Boolean>,
    val pageTurn: ViewerSettingDefinition<PageTurn>,
    val loadAheadOnlyOverWifi: ViewerSettingDefinition<Boolean>,
    val readWithLongTap: ViewerSettingDefinition<Boolean>,
    val skipRead: ViewerSettingDefinition<Boolean>,
    val skipFiltered: ViewerSettingDefinition<Boolean>,
    val skipDuplicate: ViewerSettingDefinition<Boolean>,
    val folderPerManga: ViewerSettingDefinition<Boolean>,
    /** Whether chapters play the music their source gives their pages. */
    val chapterMusic: ViewerSettingDefinition<Boolean>,
    /** The chapter music's level under the media volume, in percent on the players' volume scale. */
    val musicVolume: ViewerSettingDefinition<Int>,
) {
    val all: List<ViewerSettingDefinition<*>> = listOf(
        readingMode,
        orientation,
        chapterTransition,
        prepareNextChapter,
        pageTurn,
        loadAheadOnlyOverWifi,
        readWithLongTap,
        skipRead,
        skipFiltered,
        skipDuplicate,
        folderPerManga,
        chapterMusic,
        musicVolume,
    )
}
