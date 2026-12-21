package app.katari.entry.interactions.manga.reader.settings

import app.katari.entry.interactions.reader.preparation.ReaderChapterPreparationPreferences
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.reader.settings.MangaReaderReadingDefinitions
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.PageTurn
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.viewer.settings.shared.StandardReaderSharedSettingIds

internal fun mangaReaderReadingDefinitions(
    preferences: MangaReaderPreferences,
    chapterPreparationPreferences: ReaderChapterPreparationPreferences,
): MangaReaderReadingDefinitions {
    return MangaReaderReadingDefinitions(
        readingMode = entryInt(
            key = MangaReaderSettings.READING_MODE_KEY,
            preference = preferences.defaultReadingMode,
            validate = { value -> ReadingMode.entries.any { it.flagValue == value } },
            suggest = ::suggestedReadingMode,
        ),
        orientation = entryInt(
            key = MangaReaderSettings.ORIENTATION_KEY,
            preference = preferences.defaultOrientationType,
            validate = { value -> ReaderOrientation.entries.any { it.flagValue == value } },
        ),
        chapterTransition = entryValue(
            key = MangaReaderSettings.CHAPTER_TRANSITION_PREFERENCE_KEY,
            preference = preferences.chapterTransitionMode,
            codec = enumCodec(ChapterTransitionMode.entries),
        ),
        prepareNextChapter = entryBoolean(
            key = StandardReaderSharedSettingIds.NextChapterPreparation.value,
            preference = chapterPreparationPreferences.prepareNextChapter(MangaReaderSettings.PROVIDER_ID),
        ),
        // Entries' overrides of the switch this choice replaced keep its key
        pageTurn = entryValue("page_transitions", preferences.pageTurn, PageTurn.codec),
        loadAheadOnlyOverWifi = profileBoolean("load_ahead_only_over_wifi", preferences.loadAheadOnlyOverWifi),
        readWithLongTap = entryBoolean("read_with_long_tap", preferences.readWithLongTap),
        skipRead = profileBoolean("skip_read", preferences.skipRead),
        skipFiltered = profileBoolean("skip_filtered", preferences.skipFiltered),
        skipDuplicate = profileBoolean("skip_duplicate", preferences.skipDupe),
        folderPerManga = profileBoolean("folder_per_manga", preferences.folderPerManga),
        chapterMusic = entryBoolean("chapter_music", preferences.chapterMusic),
        musicVolume = entryInt("music_volume", preferences.musicVolume, validate = { it in 0..100 }),
    )
}
