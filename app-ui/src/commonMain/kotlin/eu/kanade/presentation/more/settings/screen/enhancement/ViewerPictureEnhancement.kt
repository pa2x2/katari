package eu.kanade.presentation.more.settings.screen.enhancement

import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.entry.interactions.settings.PictureEnhancementSettings
import app.katari.entry.viewer.settings.ViewerSettingsProvider

/** The settings a viewer enhances its pictures with; null for a viewer that doesn't. */
internal val ViewerSettingsProvider.pictureEnhancement: PictureEnhancementSettings?
    get() = when (this) {
        is MangaReaderSettings -> display.pictureEnhancement
        is AnimePlayerPreferences -> pictureEnhancement
        else -> null
    }
