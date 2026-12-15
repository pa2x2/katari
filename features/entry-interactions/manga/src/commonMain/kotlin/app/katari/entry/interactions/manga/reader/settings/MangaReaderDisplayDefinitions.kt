package app.katari.entry.interactions.manga.reader.settings

import app.katari.core.image.draw.ImageScaling
import app.katari.entry.interactions.reader.eink.ReaderEInkPreferences
import app.katari.entry.interactions.reader.settings.MangaReaderDisplayDefinitions
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.viewer.settings.ViewerSettingCodecs
import app.katari.entry.viewer.settings.shared.StandardReaderSharedSettingIds
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId

internal fun mangaReaderDisplayDefinitions(
    preferences: MangaReaderPreferences,
    eInkPreferences: ReaderEInkPreferences,
): MangaReaderDisplayDefinitions {
    return MangaReaderDisplayDefinitions(
        readerTheme = entryInt("reader_theme", preferences.readerTheme),
        showPageNumber = entryBoolean("show_page_number", preferences.showPageNumber),
        showStatusBar = entryBoolean("show_status_bar", preferences.showStatusBar),
        showNavigationBar = entryBoolean("show_navigation_bar", preferences.showNavigationBar),
        drawUnderCutout = entryBoolean("draw_under_cutout", preferences.drawUnderCutout),
        keepScreenOn = entryBoolean("keep_screen_on", preferences.keepScreenOn),
        showReadingMode = profileBoolean("show_reading_mode", preferences.showReadingMode),
        showNavigationOverlayOnStart = profileBoolean(
            "show_navigation_overlay_on_start",
            preferences.showNavigationOverlayOnStart,
        ),
        showNavigationOverlayNewUser = profileBoolean(
            "show_navigation_overlay_new_user",
            preferences.showNavigationOverlayNewUser,
        ),
        doubleTapAnimSpeed = profileInt(
            "double_tap_animation_millis",
            preferences.doubleTapAnimSpeed,
            validate = { it >= 0 },
        ),
        eInkScreen = profileBoolean(StandardReaderSharedSettingIds.EInkScreen.value, eInkPreferences.screen),
        imageScaling = entryValue("image_scaling", preferences.imageScaling, enumCodec(ImageScaling.entries)),
        imageSharpening = entryInt(
            "image_sharpening",
            preferences.imageSharpening,
            validate = { it in MangaReaderSettings.IMAGE_SHARPENING_STEPS },
        ),
        imageEnhancementPreset = entryValue(
            "image_enhancement_preset",
            preferences.imageEnhancementPreset,
            ViewerSettingCodecs.String,
            validate = { it.isEmpty() || runCatching { ImageEnhancementPresetId(it) }.isSuccess },
        ),
    )
}
