package app.katari.entry.interactions.manga.reader.settings

import app.katari.entry.interactions.reader.settings.MangaReaderNavigationDefinitions
import app.katari.entry.interactions.reader.settings.MangaReaderSettings

internal fun mangaReaderNavigationDefinitions(preferences: MangaReaderPreferences): MangaReaderNavigationDefinitions {
    return MangaReaderNavigationDefinitions(
        verticalNavigator = entryValue(
            "vertical_navigator_modes",
            preferences.verticalNavigator,
            readingModeSetCodec(),
        ),
        verticalNavigatorOnLeft = entryBoolean("vertical_navigator_on_left", preferences.verticalNavigatorOnLeft),
        verticalNavigatorHeight = entryInt(
            "vertical_navigator_height",
            preferences.verticalNavigatorHeight,
            validate = { it in 0..100 },
        ),
        volumeKeys = entryBoolean("read_with_volume_keys", preferences.readWithVolumeKeys),
        volumeKeysInverted = entryBoolean(
            "read_with_volume_keys_inverted",
            preferences.readWithVolumeKeysInverted,
        ),
        autoScrollEnabled = entryBoolean("auto_scroll_enabled", preferences.autoScrollEnabled),
        autoScrollSpeed = entryInt(
            "auto_scroll_speed",
            preferences.autoScrollSpeed,
            validate = { it in MangaReaderSettings.AUTO_SCROLL_SPEED_RANGE },
        ),
    )
}
